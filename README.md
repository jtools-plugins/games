# JTools Games

JTools Games 收录了可在 JetBrains IDE 的 JTools 中运行的桌面棋类游戏。每个游戏都是独立的 Java Swing 插件，可以单独安装和构建。

| 游戏 | 简介 | 插件包 |
| --- | --- | --- |
| [五子棋](gomoku/README.md) | 15×15 棋盘，支持对弈电脑和本地双人对战 | [下载 JAR](gomoku/gomoku-1.0.0-plugin.jar) |
| [中国象棋](xiangqi/README.md) | 9×10 棋盘，执红对弈电脑，支持中文记谱 | [下载 JAR](xiangqi/xiangqi-1.0.0-plugin.jar) |

## 开始游戏

1. 在 JetBrains IDE 中安装并打开 JTools。
2. 在 JTools 中导入上表中的游戏插件 JAR。
3. 从 JTools 打开 `Gomoku` 或 `Xiangqi`。

[JTools 插件页面](https://plugins.jetbrains.com/plugin/25448-jtools)

## 从源码构建

在对应的游戏目录运行下列命令。需要本机 Gradle 和 JTools SDK，Java 编译目标为 11。

```sh
gradle test
gradle shadowJar
```

Gradle 默认使用 `~/.jtools/sdk/sdk.jar`。SDK 安装在其他位置时，给 Gradle 命令附加 `-PjtoolsSdk=/path/to/sdk.jar`。打包产物位于对应游戏的 `build/libs/`。
