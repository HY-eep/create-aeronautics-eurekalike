# 航空学：船舵

A single-item **Create Aeronautics / Sable** addon for Minecraft 1.21.1 (NeoForge).

| 项目 | 内容 |
|---|---|
| 版本 | 1.0.0 |
| 模组 ID | `aeronautics_helm` |
| 方块 / 物品 ID | `aeronautics_helm:oak_ship_helm`（橡木船舵） |
| Minecraft / NeoForge | 1.21.1 / 21.1.249 |
| 许可 | MIT |

![未组装时的船舵界面](docs/helm-gui-unassembled.png)

![组装后进入驾驶状态的界面](docs/helm-gui-driving.png)

## 功能

- 仅新增一个方块/物品“橡木船舵”。
- 右键打开一个不暂停世界的驾驶台。
- 未组装时，点击“组装船只”，把以船舵为起点、相互连通的方块交给 Sable 组装成物理船只。
- 组装后再次右键船舵，使用 `W` / `S` 推进和后退，使用 `A` / `D` 左转和右转。
- 驾驶台每 5 tick 发送一次输入心跳；松开按键自动回到零输入，按 `ESC` 或关闭界面会释放船舵。
- 同一船舵同时只允许一名玩家驾驶。
- 控制范围 64 格；输入超过 100 tick 没有更新时会自动释放。
- 数据包标签 `aeronautics_helm:assemble_blacklist` 定义不会被组装的方块。

## 环境与依赖

- Minecraft 1.21.1
- NeoForge 21.1.249（声明最低版本 21.1.228）
- Sable 2.0.5（声明范围 2.0.x）
- Create Aeronautics 1.3.2 及以上
- Create 6.0.10 及以上（Create Aeronautics 需要）

## 安装

1. 将 Release 中的 `create-aeronautics-eurekalike-1.21.1-1.0.0.jar` 放入目标实例的 `mods`。
2. 确认 Sable、Create Aeronautics 和 Create 已安装。
3. 使用 Java 21 启动 Minecraft 1.21.1。

## 合成

```text
木棍      橡木栅栏   木棍
橡木栅栏  金锭       橡木栅栏
木棍      橡木台阶   木棍
```

## 使用方法（1.0.0）

1. 把橡木船舵放在结构上，右键打开界面。
2. 点击 **组装船只**。组装成功后界面关闭。
3. 再次右键船舵，按住 `W` / `S` 控制前进/后退，按住 `A` / `D` 左右转向。
4. 按 `ESC` 或“离开船舵”释放控制。
5. 要拆解已经组装的船体，请使用 Create Aeronautics 的 Physics Assembler。

## 已知限制

- 没有“拆解 / 对齐”按钮。
- 不提供升力，也不提供垂直推进/爬升控制；船必须依靠其他方块或装置保持浮空。
- 没有专用座椅；玩家直接站在船体上操作驾驶台。
- 未单独运行专用服务端测试。

## 验证

- 在 Minecraft 1.21.1 + NeoForge 21.1.249 + Create 6.0.10 + Create Aeronautics 1.3.2 + Sable 2.0.5 中验证了组装、推进、转向和界面链路。
- 在本项目的 229 模组目标环境中成功加载并进入世界；目标包自身存在一些与本模组无关的告警。
- 最终 jar 的 SHA-256：`B512E645794DA436D55FA32DF0D6BCDACBC8AC7107137D2B32588DC4FA1169C2`。

## 源码与发布

- 源码位于 `src/main/java` 与 `src/main/resources`。
- 每个版本的 jar 作为 GitHub Release 附件发布。
- 本仓库不包含开发测试世界、测试 harness 或目标模组存档。

## 许可

MIT，详见 `LICENSE`。
