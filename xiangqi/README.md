# 中国象棋 Xiangqi

中国象棋是运行在 JTools 中的 Java Swing 游戏。玩家在 9×10 棋盘上执红先行，电脑执黑应对，侧栏以中文记谱显示双方的走法。

## 游戏截图

![JTools 中国象棋对局界面](docs/gameplay.png)

## 玩法

- 点击红方棋子，棋盘会用绿点标出合法落点。点击绿点走棋，随后由电脑应对。
- 在侧栏选择三档棋力中的一档，并查看当前行棋方和棋谱。
- 「提示」可给出建议走法，「悔棋」可撤回走法，「新对局」可重新开局。

## 启动与构建

在 JTools 中导入 [xiangqi-1.0.0-plugin.jar](xiangqi-1.0.0-plugin.jar)，然后打开 `Xiangqi`。

使用 Gradle 在 `xiangqi/` 目录运行测试和打包。SDK 路径配置见[仓库说明](../README.md#从源码构建)。

```sh
gradle test
gradle shadowJar
```

打包产物位于 `build/libs/xiangqi-1.0.0-plugin.jar`。
