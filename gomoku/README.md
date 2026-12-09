# 五子棋 Gomoku

五子棋是运行在 JTools 中的 Java Swing 游戏。黑棋先行，双方在 15×15 棋盘的交叉点上轮流落子，率先横、竖或斜向连成至少五颗同色棋子的一方获胜。

## 游戏截图

![JTools 五子棋对局界面](docs/gameplay.png)

## 玩法

- 选择「人机」对弈电脑，或选择「双人」在同一台电脑上轮流落子。
- 人机模式提供三档难度，可在开局前选择执黑先行或执白后行。
- 点击棋盘交叉点落子。棋盘会标记最后一手，侧栏可查看棋谱。
- 「提示」可给出建议落点，「悔棋」可撤回落子，「新对局」可重新开局。

## 启动与构建

在 JTools 中导入 [gomoku-1.0.0-plugin.jar](gomoku-1.0.0-plugin.jar)，然后打开 `Gomoku`。

使用 Gradle 在 `gomoku/` 目录运行测试和打包。SDK 路径配置见[仓库说明](../README.md#从源码构建)。

```sh
gradle test
gradle shadowJar
```

打包产物位于 `build/libs/gomoku-1.0.0-plugin.jar`。
