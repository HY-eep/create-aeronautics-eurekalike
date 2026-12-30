package com.hyeep.aeronauticshelm.blockentity;

import com.hyeep.aeronauticshelm.AeronauticsHelm;
import com.hyeep.aeronauticshelm.network.HelmScreenStatePayload;
import com.hyeep.aeronauticshelm.registry.ModBlockEntities;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.force.ForceTotal;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.List;
import java.util.UUID;

/**
 * Helm logic.  One block entity is both:
 *
 * <ul>
 *   <li>the server-side source of the currently selected throttle/turn input;</li>
 *   <li>a Sable {@link BlockEntitySubLevelActor} that queues a propulsion force,
 *       yaw torque and uprighting torque once per physics sub-step.</li>
 * </ul>
 *
 * <p>All force/torque vectors handed to Sable are in sub-level local
 * coordinates.  Velocities read from Sable are global, so the world-space
 * desired velocity is converted before it is queued.</p>
 */
public class ShipHelmBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    /** Datapack-overridable tag of blocks that should never be picked up by assembly. */
    public static final TagKey<Block> ASSEMBLE_BLACKLIST = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(AeronauticsHelm.MOD_ID, "assemble_blacklist")
    );

    private static final int MAX_ASSEMBLY_BLOCKS = 100_000;
    private static final double MAX_CONTROL_DISTANCE = 64.0D;
    private static final double BROADCAST_DISTANCE = 64.0D;
    private static final long INPUT_TIMEOUT_TICKS = 100L;

    // -- Steering tuning -----------------------------------------------------
    private static final double MAX_FORWARD_SPEED = 6.0D;
    private static final double MAX_REVERSE_SPEED = 2.5D;
    private static final double HORIZONTAL_ACCEL_GAIN = 4.0D;
    private static final double MAX_HORIZONTAL_ACCEL = 18.0D;

    private static final double TURN_SPEED = 2.5D;   // metres/second at the hull radius
    private static final double TURN_ACCEL = 36.0D;  // metres/second^2 at the hull radius
    private static final double TURN_GAIN = 8.0D;
    private static final double MIN_TURN_RADIUS = 1.0D;
    private static final double MAX_TURN_RADIUS = 16.0D;

    // -- Levelling / roll stabilisation --------------------------------------
    // Tuning follows Eureka's ship stabiliser: correct the ship's up vector
    // toward world-up and damp roll/pitch rates while leaving yaw control to
    // the helm.  This prevents a turn from heeling the vessel over.
    private static final double STABILIZATION_GAIN = 15.0D;
    private static final double STABILIZATION_SPEED_MASS_FACTOR = 70.0D;
    private static final double STABILIZATION_SPEED_FACTOR = 0.1D;
    private static final double STABILIZATION_DEADZONE = 0.01D;

    @Nullable
    private UUID pilot;
    private boolean active;
    private float throttle;
    private float turnInput;
    private long lastInputGameTime;
    private long lastValidationGameTime = Long.MIN_VALUE;
    private boolean assembling;

    public ShipHelmBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OAK_SHIP_HELM.get(), pos, state);
    }

    // -- UI / network entry points -----------------------------------------

    /**
     * Handles a server-side block interaction.  Unassembled or sneaking use
     * opens the console; otherwise the player enters the screen-less driving
     * state.
     */
    public void handleUse(ServerPlayer player, boolean secondaryUse) {
        if (!(this.level instanceof ServerLevel level) || level.isClientSide || player.serverLevel() != level) {
            return;
        }
        if (this.assembling) {
            return;
        }
        if (!this.isAssembled(level) || secondaryUse) {
            this.openScreen(player);
            return;
        }
        this.startDriving(player);
    }

    /**
     * Opens the management console.  The console itself is never a driving
     * session.  If the player currently driving this helm opens it, their
     * driving session ends first.
     */
    public void openScreen(ServerPlayer player) {
        if (!(this.level instanceof ServerLevel level) || level.isClientSide || player.serverLevel() != level) {
            return;
        }

        UUID playerId = player.getUUID();
        boolean released = false;
        if (playerId.equals(this.pilot)) {
            this.clearPilot();
            released = true;
        } else if (!this.isAssembled(level) && this.pilot != null) {
            this.clearPilot();
            released = true;
        }

        if (released) {
            this.broadcastState(level, this.getPhysicalCenter(level));
        }
        this.sendState(level, player, true, false);
    }

    /**
     * Enters the screen-less driving state.  A driving session can only be
     * started by a block right-click; the GUI never claims it.
     */
    public void startDriving(ServerPlayer player) {
        if (!(this.level instanceof ServerLevel level) || level.isClientSide || player.serverLevel() != level) {
            return;
        }
        if (this.assembling || !this.isAssembled(level)) {
            return;
        }

        UUID playerId = player.getUUID();
        Vec3 helmCenter = this.getPhysicalCenter(level);
        if (player.position().distanceToSqr(helmCenter) > MAX_CONTROL_DISTANCE * MAX_CONTROL_DISTANCE) {
            player.displayClientMessage(Component.translatable("message.aeronautics_helm.control_too_far"), true);
            return;
        }

        if (this.pilot != null) {
            if (this.active && this.pilot.equals(playerId)) {
                // Already at the helm; repeated right-clicks do not toggle.
                return;
            }
            if (this.active) {
                ServerPlayer other = level.getServer().getPlayerList().getPlayer(this.pilot);
                if (other != null && !other.isRemoved() && other.level() == level) {
                    player.displayClientMessage(
                            Component.translatable("gui.aeronautics_helm.status.occupied"), true
                    );
                    return;
                }
            }
            this.clearPilot();
        }

        this.pilot = playerId;
        this.active = true;
        this.throttle = 0.0F;
        this.turnInput = 0.0F;
        this.lastInputGameTime = level.getGameTime();
        this.broadcastState(level, helmCenter);
        player.displayClientMessage(Component.translatable("message.aeronautics_helm.start_driving"), true);
    }

    /**
     * Receives client-side W/S/A/D heartbeats for an already-started driving
     * session.  A heartbeat may never claim a free helm.
     */
    public void handleControl(ServerPlayer player, float requestedThrottle, float requestedTurn, boolean requestedActive) {
        if (!(this.level instanceof ServerLevel level) || level.isClientSide || player.serverLevel() != level) {
            return;
        }

        UUID playerId = player.getUUID();
        if (!this.isAssembled(level)) {
            if (this.pilot != null && playerId.equals(this.pilot)) {
                this.releasePilotAndNotify(level, player, null);
            }
            return;
        }

        Vec3 helmCenter = this.getPhysicalCenter(level);
        if (player.position().distanceToSqr(helmCenter) > MAX_CONTROL_DISTANCE * MAX_CONTROL_DISTANCE) {
            if (this.pilot != null && playerId.equals(this.pilot)) {
                this.releasePilotAndNotify(level, player, "message.aeronautics_helm.control_too_far");
            } else {
                this.sendState(level, player, false, true);
            }
            return;
        }

        if (!requestedActive) {
            if (playerId.equals(this.pilot)) {
                this.releasePilotAndNotify(level, null, null);
            }
            return;
        }

        if (!this.active || !playerId.equals(this.pilot)) {
            return;
        }

        this.throttle = sanitizeInput(requestedThrottle);
        this.turnInput = sanitizeInput(requestedTurn);
        this.lastInputGameTime = level.getGameTime();
    }

    public void handleAction(ServerPlayer player, int action) {
        if (action != com.hyeep.aeronauticshelm.network.HelmActionPayload.ACTION_ASSEMBLE) {
            return;
        }

        if (!(this.level instanceof ServerLevel level) || level.isClientSide || player.serverLevel() != level) {
            return;
        }
        if (this.assembling) {
            return;
        }

        Vec3 helmCenter = this.getPhysicalCenter(level);
        if (player.position().distanceToSqr(helmCenter) > MAX_CONTROL_DISTANCE * MAX_CONTROL_DISTANCE) {
            player.displayClientMessage(Component.translatable("message.aeronautics_helm.control_too_far"), true);
            this.sendState(level, player, false, true);
            return;
        }

        if (this.isAssembled(level)) {
            player.displayClientMessage(Component.translatable("message.aeronautics_helm.already_assembled"), true);
            this.sendState(level, player, false, false);
            return;
        }

        this.assembling = true;
        try {
            this.clearPilot();
            SubLevelAssemblyHelper.GatherResult gather = SubLevelAssemblyHelper.gatherConnectedBlocks(
                    this.worldPosition,
                    level,
                    MAX_ASSEMBLY_BLOCKS,
                    (fromPos, fromState, toPos, toState, direction) ->
                            !toState.isAir() && !toState.is(ASSEMBLE_BLACKLIST)
            );

            switch (gather.assemblyState()) {
                case TOO_MANY_BLOCKS -> {
                    player.displayClientMessage(Component.translatable(
                            "message.aeronautics_helm.assembled_too_large", MAX_ASSEMBLY_BLOCKS
                    ), true);
                    this.sendState(level, player, false, false);
                    return;
                }
                case NO_BLOCKS -> {
                    player.displayClientMessage(Component.translatable("message.aeronautics_helm.no_blocks"), true);
                    this.sendState(level, player, false, false);
                    return;
                }
                case SUCCESS -> {
                    // Continue below.
                }
            }

            if (gather.blocks() == null || gather.boundingBox() == null) {
                player.displayClientMessage(Component.translatable("message.aeronautics_helm.no_blocks"), true);
                this.sendState(level, player, false, false);
                return;
            }

            level.playSound(null, this.worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.65F, 1.25F);
            ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(
                    level, this.worldPosition, gather.blocks(), gather.boundingBox()
            );

            if (subLevel == null) {
                player.displayClientMessage(Component.translatable("message.aeronautics_helm.assembly_failed"), true);
                this.sendState(level, player, false, false);
                return;
            }

            AeronauticsHelm.LOGGER.info(
                    "Assembled a Sable sub-level from {} blocks at helm {} for {}",
                    gather.blocks().size(), this.worldPosition, player.getGameProfile().getName()
            );

            player.displayClientMessage(Component.translatable("message.aeronautics_helm.assembled"), true);
            // The helm block entity has moved into the new sub-level.  Close all
            // nearby helm screens so that nobody believes the old block position
            // is still the active console.
            this.broadcastClose(level, helmCenter);
        } catch (Throwable throwable) {
            AeronauticsHelm.LOGGER.error("Failed to assemble a ship from helm at {}", this.worldPosition, throwable);
            player.displayClientMessage(Component.translatable("message.aeronautics_helm.assembly_failed"), true);
            this.sendState(level, player, false, false);
        } finally {
            this.assembling = false;
        }
    }

    // -- Sable physics ------------------------------------------------------

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
        if (timeStep <= 0.0D) {
            return;
        }

        // Validate and release an active driving session, but do not return when
        // the helm is idle: levelling is a passive property of every assembled
        // helm.  The release path has already cleared active/pilot by the time
        // applyForces is called below.
        if (this.active && this.pilot != null) {
            ServerLevel level = subLevel.getLevel();
            long gameTime = level.getGameTime();
            if (gameTime - this.lastValidationGameTime >= 10L) {
                this.lastValidationGameTime = gameTime;
                this.validatePilot(level, subLevel, gameTime);
            }
        }

        this.applyForces(subLevel, handle, timeStep, this.active && this.pilot != null);
    }

    private boolean validatePilot(ServerLevel level, ServerSubLevel subLevel, long gameTime) {
        if (this.pilot == null) {
            this.clearPilot();
            return false;
        }

        ServerPlayer player = level.getServer().getPlayerList().getPlayer(this.pilot);
        if (player == null || player.isRemoved() || player.level() != level) {
            this.releasePilotAndNotify(level, null, null);
            return false;
        }

        Vec3 helmCenter = subLevel.logicalPose().transformPosition(Vec3.atCenterOf(this.worldPosition));
        if (player.position().distanceToSqr(helmCenter) > MAX_CONTROL_DISTANCE * MAX_CONTROL_DISTANCE) {
            this.releasePilotAndNotify(level, player, "message.aeronautics_helm.control_too_far");
            return false;
        }

        if (gameTime - this.lastInputGameTime > INPUT_TIMEOUT_TICKS) {
            this.releasePilotAndNotify(level, player, "message.aeronautics_helm.control_timeout");
            return false;
        }

        return true;
    }

    private void applyForces(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep, boolean driving) {
        MassData massData = subLevel.getMassTracker();
        if (massData == null) {
            return;
        }
        double mass = massData.getMass();
        if (!Double.isFinite(mass) || mass <= 0.0D) {
            return;
        }

        Pose3dc pose = subLevel.logicalPose();
        Vector3d currentVelocity = handle.getLinearVelocity(new Vector3d());
        Vector3d angularVelocity = handle.getAngularVelocity(new Vector3d());
        Vector3d localImpulse = new Vector3d();
        Vector3d localAngularAcceleration = new Vector3d();

        if (driving) {
            Direction facing = this.getBlockState().getValue(HorizontalDirectionalBlock.FACING);

            // Ship forward in local coordinates, then rotated into the world.
            // The helm's facing is the ship's forward direction.
            Vector3d worldForward = pose.orientation().transform(
                    new Vector3d(facing.getStepX(), 0.0D, facing.getStepZ()),
                    new Vector3d()
            );
            worldForward.y = 0.0D;
            if (worldForward.lengthSquared() < 1.0E-8D) {
                worldForward.set(facing.getStepX(), 0.0D, facing.getStepZ());
            }
            worldForward.normalize();

            double targetSpeed = this.throttle >= 0.0F
                    ? this.throttle * MAX_FORWARD_SPEED
                    : this.throttle * MAX_REVERSE_SPEED;

            Vector3d targetHorizontalVelocity = new Vector3d(
                    worldForward.x * targetSpeed, 0.0D, worldForward.z * targetSpeed
            );
            Vector3d currentHorizontalVelocity = new Vector3d(
                    currentVelocity.x, 0.0D, currentVelocity.z
            );
            Vector3d acceleration = targetHorizontalVelocity
                    .sub(currentHorizontalVelocity, new Vector3d())
                    .mul(HORIZONTAL_ACCEL_GAIN, new Vector3d());

            double accelerationLength = acceleration.length();
            if (accelerationLength > MAX_HORIZONTAL_ACCEL) {
                acceleration.mul(MAX_HORIZONTAL_ACCEL / accelerationLength);
            }

            Vector3d worldImpulse = acceleration.mul(mass * timeStep, new Vector3d());
            localImpulse.set(pose.orientation().transformInverse(worldImpulse, new Vector3d()));

            double currentYawRate = angularVelocity.y;
            double turnRadius = this.computeTurnRadius(subLevel);
            double maxYawRate = Mth.clamp(TURN_SPEED / turnRadius, 0.08D, 1.5D);
            double maxYawAcceleration = TURN_ACCEL / turnRadius;
            double targetYawRate = this.turnInput * maxYawRate;
            double yawAcceleration = Mth.clamp(
                    (targetYawRate - currentYawRate) * TURN_GAIN,
                    -maxYawAcceleration,
                    maxYawAcceleration
            );

            // Yaw is a rotation about global +Y.  Express that axis in local
            // coordinates, then use the local inertia tensor.
            Vector3d localUp = pose.orientation().transformInverse(new Vector3d(0.0D, 1.0D, 0.0D), new Vector3d());
            localAngularAcceleration.set(localUp).mul(yawAcceleration);
        }

        // The levelling stabiliser is always active for an assembled helm.
        // While driving it is accumulated with the yaw control into the same
        // angular-acceleration vector so both torques are applied atomically.
        Vector3d worldStabilizationAcceleration = this.computeStabilizationAngularAcceleration(
                pose, angularVelocity, currentVelocity, mass
        );
        localAngularAcceleration.add(
                pose.orientation().transformInverse(worldStabilizationAcceleration, new Vector3d())
        );
        Vector3d localTorque = massData.getInertiaTensor()
                .transform(localAngularAcceleration, new Vector3d())
                .mul(timeStep);

        ForceTotal forceTotal = subLevel
                .getOrCreateQueuedForceGroup(ForceGroups.PROPULSION.get())
                .getForceTotal();
        forceTotal.applyLinearAndAngularImpulse(localImpulse, localTorque);
    }

    private double computeTurnRadius(ServerSubLevel subLevel) {
        BoundingBox3dc bounds = subLevel.boundingBox();
        double halfX = (bounds.maxX() - bounds.minX()) * 0.5D;
        double halfZ = (bounds.maxZ() - bounds.minZ()) * 0.5D;
        double radius = Math.sqrt(halfX * halfX + halfZ * halfZ);
        return Mth.clamp(radius, MIN_TURN_RADIUS, MAX_TURN_RADIUS);
    }

    /**
     * Angular acceleration (world space) that levels the vessel and damps
     * roll/pitch rotation.  Yaw is deliberately left free so the helm can
     * steer; the yaw controller above remains the only source of intentional
     * rotation about world-up.
     */
    private Vector3d computeStabilizationAngularAcceleration(
            Pose3dc pose,
            Vector3d angularVelocity,
            Vector3d linearVelocity,
            double mass
    ) {
        Vector3d worldUp = new Vector3d(0.0D, 1.0D, 0.0D);
        Vector3d shipUp = pose.orientation().transform(new Vector3d(0.0D, 1.0D, 0.0D), new Vector3d());
        double tilt = Math.acos(Mth.clamp(shipUp.dot(worldUp), -1.0D, 1.0D));

        Vector3d idealAngularAcceleration = new Vector3d();
        if (tilt > STABILIZATION_DEADZONE) {
            Vector3d correctionAxis = shipUp.cross(worldUp, new Vector3d());
            if (correctionAxis.lengthSquared() > 1.0E-8D) {
                idealAngularAcceleration.set(correctionAxis.normalize()).mul(tilt);
            }
        }

        // Damp roll and pitch rates by removing the x/z components of the
        // world angular velocity.  The y component (yaw) is intentionally kept.
        idealAngularAcceleration.x -= angularVelocity.x;
        idealAngularAcceleration.z -= angularVelocity.z;

        double speed = linearVelocity.length();
        double instability = Math.max(
                1.0D,
                speed * speed * STABILIZATION_SPEED_MASS_FACTOR / mass
                        + speed * STABILIZATION_SPEED_FACTOR
        );
        return idealAngularAcceleration.mul(STABILIZATION_GAIN / instability);
    }

    // -- State / helpers ----------------------------------------------------

    private boolean isAssembled(ServerLevel level) {
        return Sable.HELPER.getContaining(level, this.worldPosition) != null;
    }

    /**
     * @return whether a player is currently in the screen-less driving state
     *         on this helm.  Useful for integrations and diagnostics.
     */
    public boolean isBeingDriven() {
        return this.active && this.pilot != null;
    }

    private Vec3 getPhysicalCenter(ServerLevel level) {
        Vec3 center = Vec3.atCenterOf(this.worldPosition);
        var subLevel = Sable.HELPER.getContaining(level, this.worldPosition);
        if (subLevel != null) {
            center = subLevel.logicalPose().transformPosition(center);
        }
        return center;
    }

    private void clearPilot() {
        this.pilot = null;
        this.active = false;
        this.throttle = 0.0F;
        this.turnInput = 0.0F;
    }

    /**
     * Releases the helm and optionally closes/informs the player whose session
     * ended.  Nearby clients receive a state update so any open console stops
     * showing a stale lock.
     */
    private void releasePilotAndNotify(ServerLevel level, @Nullable ServerPlayer player, @Nullable String messageKey) {
        if (this.pilot == null && !this.active) {
            return;
        }

        this.clearPilot();

        if (player != null) {
            if (messageKey != null) {
                player.displayClientMessage(Component.translatable(messageKey), true);
            }
            this.sendState(level, player, false, true);
        }

        this.broadcastState(level, this.getPhysicalCenter(level));
    }

    private int stateFlags(ServerLevel level, @Nullable UUID targetId, boolean openScreen, boolean closeScreen) {
        int flags = 0;
        if (this.isAssembled(level)) {
            flags |= HelmScreenStatePayload.FLAG_ASSEMBLED;
        }
        if (this.active && this.pilot != null) {
            if (this.pilot.equals(targetId)) {
                flags |= HelmScreenStatePayload.FLAG_CONTROLLING;
            } else {
                flags |= HelmScreenStatePayload.FLAG_OTHER_PILOT;
            }
        }
        if (openScreen) {
            flags |= HelmScreenStatePayload.FLAG_OPEN_SCREEN;
        }
        if (closeScreen) {
            flags |= HelmScreenStatePayload.FLAG_CLOSE_SCREEN;
        }
        return flags;
    }

    private void sendState(ServerLevel level, ServerPlayer target, boolean openScreen, boolean closeScreen) {
        int flags = this.stateFlags(level, target.getUUID(), openScreen, closeScreen);
        float sentThrottle = 0.0F;
        float sentTurn = 0.0F;
        if (this.active && target.getUUID().equals(this.pilot)) {
            sentThrottle = this.throttle;
            sentTurn = this.turnInput;
        }
        PacketDistributor.sendToPlayer(
                target,
                new HelmScreenStatePayload(this.worldPosition, flags, sentThrottle, sentTurn)
        );
    }

    private void broadcastState(ServerLevel level, Vec3 center) {
        List<ServerPlayer> players = List.copyOf(level.players());
        double maxDistanceSqr = BROADCAST_DISTANCE * BROADCAST_DISTANCE;
        for (ServerPlayer target : players) {
            if (target.position().distanceToSqr(center) > maxDistanceSqr) {
                continue;
            }
            int flags = this.stateFlags(level, target.getUUID(), false, false);
            float sentThrottle = 0.0F;
            float sentTurn = 0.0F;
            if (this.active && target.getUUID().equals(this.pilot)) {
                sentThrottle = this.throttle;
                sentTurn = this.turnInput;
            }
            PacketDistributor.sendToPlayer(
                    target,
                    new HelmScreenStatePayload(this.worldPosition, flags, sentThrottle, sentTurn)
            );
        }
    }

    private void broadcastClose(ServerLevel level, Vec3 center) {
        List<ServerPlayer> players = List.copyOf(level.players());
        double maxDistanceSqr = BROADCAST_DISTANCE * BROADCAST_DISTANCE;
        for (ServerPlayer target : players) {
            if (target.position().distanceToSqr(center) > maxDistanceSqr) {
                continue;
            }
            PacketDistributor.sendToPlayer(
                    target,
                    new HelmScreenStatePayload(
                            this.worldPosition,
                            HelmScreenStatePayload.FLAG_CLOSE_SCREEN,
                            0.0F,
                            0.0F
                    )
            );
        }
    }

    private static float sanitizeInput(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Mth.clamp(value, -1.0F, 1.0F);
    }

    @Override
    public void setRemoved() {
        this.clearPilot();
        super.setRemoved();
    }
}
