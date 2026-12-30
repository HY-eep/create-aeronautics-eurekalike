# Changelog

## 1.1.1-fix1

- Made roll/pitch stabilisation permanently active for every assembled helm, including when no driver is present (`isBeingDriven=false`).
- Redesigned the helm model and added six custom Create-style textures: brass rim/hub, andesite casing over dark oak, dark wood spokes, rivets, a gear-inlaid base, a brass collar and mounting bolts.
- Fixed idle rolling/listing; drive-only state remains unchanged.
- Network payload version remains 2.

## 1.1.1

- Added an Eureka-style uprighting torque for the driving state.
- Corrects roll/pitch tilt toward world-up and damps roll/pitch angular velocity while leaving yaw control untouched.
- Fixes severe rolling/listing when turning; propulsion, steering, assembly and interaction behavior are unchanged.
- Network payload version remains 2.

## 1.1.0

- Changed helm interaction: unassembled right-click opens the management GUI; assembled right-click enters screen-less driving; assembled Shift+Right-click opens the management GUI.
- The GUI no longer enters driving or claims control. Opening the GUI while driving releases the driving session.
- Driving now happens through a separate client controller with W/S/A/D polling and input heartbeats. Any open screen, Shift, dimension change or disconnect ends driving.
- Blocked local player movement while driving so the driver stays on deck.
- Management GUI redesigned as a console (status and hints only; no throttle/steering bars or drive/leave buttons).
- Assembly behavior, blacklist tag, propulsion physics and steering parameters are unchanged.
- Network payload version bumped from 1 to 2.

## 1.0.0

- Initial release.
- Adds the single block/item Oak Ship Helm.
- Assembles a connected structure into a Sable sub-level.
- Provides a helm GUI with W/S throttle and A/D steering.
