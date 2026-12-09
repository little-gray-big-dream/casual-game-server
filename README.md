# casual-game-server

基于 RTG 的多人休闲游戏业务服务。使用 Java 21、Maven 和 Spring Boot 3.5.16，打包为独立的可执行 JAR。RTG Starter 提供房间、匹配、会话和网络入口。

新增玩法时，分包、枚举、配置和本地测试遵循[项目开发约定](AGENTS.md)。

## 本地启动

本项目依赖 `com.maple:rtg-spring-boot-starter:0.3.0`。首次在新机器构建时，先将 RTG 安装到同一个 Maven 本地仓库。从本项目的上级目录执行以下命令，已有对应版本的开发机可直接构建业务服务。

```sh
git clone https://github.com/little-gray-big-dream/RTG.git
git -C RTG checkout 9f7f85260315fbd1a9e74cfc27a024d5946a00e4
mvn -f RTG/pom.xml clean install
```

在 `casual-game-server` 根目录执行以下命令。`mvn -v` 应显示 Java 21。

```sh
mvn clean verify
java -jar target/casual-game-server-0.1.0-SNAPSHOT.jar
```

服务默认监听 `8080`，可用环境变量 `SERVER_PORT` 调整。默认配置可直接在本地 JVM 启动。GitHub Actions 在干净环境安装上述固定提交的 RTG，再编译和打包业务服务。

## 环境配置

同一个 JAR 支持 `dev`（开发）、`test`（测试）、`pre`（预发布）和 `prod`（生产）。直接启动使用 `dev`。部署时设置 `SPRING_PROFILES_ACTIVE`，也可以用启动参数指定环境，例如启动预发布环境：

```sh
java -jar target/casual-game-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=pre
```

`src/main/resources/application.yml` 保存共用玩法参数，并导入 `bootstrap.yml`。公共端口和日志格式放在 `bootstrap.yml`，各环境的差异放在 `bootstrap-dev.yml`、`bootstrap-test.yml`、`bootstrap-pre.yml` 和 `bootstrap-prod.yml`。环境文件沿用 `fishing` 的 `config.env`，启动日志会显示 `[dev]`、`[test]`、`[pre]` 或 `[prod]`。实际外部服务地址和凭据由部署环境提供。

## 分层与玩法接入

从一次出杆读黑八代码。`controller/eightball/EightBallController` 收到 `shoot`，交给 `manager/eightball/EightBallManager` 推进球桌和判定回合，客户端收到 `entity/eightball/EightBallView` 快照。单打和双打在 `config/eightball` 中注册。玩法目录走 `GameCatalogController → GameCatalogManager → GameTypeDao`。[前端联调协议](docs/eight-ball-v1.md) · [TypeScript 类型](docs/eight-ball-v1.d.ts)

## 联调入口

| 入口 | 检验方式 |
| --- | --- |
| `GET /api/games` | 返回美式 8 球的单打与双打注册，含 `gameId`、`family`、`minSeats` 和 `maxSeats`。 |
| `GET /ping?pingTime=123` | RTG 的 HTTP 入口返回 `{"pingTime":123}`。 |
| `ws://localhost:8080/ws/v1` | 连接后发 `{"op":"ping","pingTime":123}`，应收到 `{"type":"pong","pingTime":123}`。 |

客户端进房、准备、操作、断线恢复沿用 RTG 公共协议。可选的渠道认证、Redis 或 MySQL 按部署环境配置。[RTG 协议](https://github.com/little-gray-big-dream/RTG/blob/9f7f85260315fbd1a9e74cfc27a024d5946a00e4/docs/protocol.md) · [部署配置](https://github.com/little-gray-big-dream/RTG/blob/9f7f85260315fbd1a9e74cfc27a024d5946a00e4/docs/platform.md)
