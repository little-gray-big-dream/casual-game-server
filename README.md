# casual-game-server

基于 RTG 的多人休闲游戏业务服务。使用 Java 21、Maven 和 Spring Boot 3.5.16，打包为独立的可执行 JAR。RTG Starter 提供房间、匹配、会话和网络入口。

## 本地启动

本项目依赖 `io.github.littlegraybigdream:rtg-spring-boot-starter:0.3.0`。首次在新机器构建时，先将 RTG 安装到同一个 Maven 本地仓库。从本项目的上级目录执行以下命令，已有对应版本的开发机可直接构建业务服务。

```sh
git clone https://github.com/little-gray-big-dream/RTG.git
git -C RTG checkout f46abc67622ea689fd5d4db359620a28072ddfaa
mvn -f RTG/pom.xml clean install
```

在 `casual-game-server` 根目录执行以下命令。`mvn -v` 应显示 Java 21。

```sh
mvn clean verify
java -jar target/casual-game-server-0.1.0-SNAPSHOT.jar
```

服务默认监听 `8080`，可用环境变量 `SERVER_PORT` 调整。默认配置可直接在本地 JVM 启动。GitHub Actions 在干净环境安装上述固定提交的 RTG，再运行本项目的测试与打包。

## 分层与玩法接入

| 包 | 职责 |
| --- | --- |
| `controller` | 接收客户端请求。`GameCatalogController` 提供 `GET /api/games`。 |
| `service` | 编排业务。`GameCatalogService` 将注册信息转换为客户端可见的玩法 ID、家族和人数范围。 |
| `repository` | 读取业务数据。`GameTypeRepository` 使用 RTG 同样消费的 `GameType` Bean，按 ID 排序。后续持久化查询也放在这一层。 |

美式 8 球在 `eightball` 包内实现 `Game.Timed`，注册 `eight-ball-1v1` 和 `eight-ball-2v2` 两种房间。服务端负责球桌模拟、轮流击球、犯规和判胜。前端发送瞄准、出杆或摆球操作，按服务端快照渲染。[前端联调协议](docs/eight-ball-v1.md) · [TypeScript 类型](docs/eight-ball-v1.d.ts)

## 联调入口

| 入口 | 检验方式 |
| --- | --- |
| `GET /api/games` | 返回美式 8 球的单打与双打注册，含 `gameId`、`family`、`minSeats` 和 `maxSeats`。 |
| `GET /ping?pingTime=123` | RTG 的 HTTP 入口返回 `{"pingTime":123}`。 |
| `ws://localhost:8080/ws/v1` | 连接后发 `{"op":"ping","pingTime":123}`，应收到 `{"type":"pong","pingTime":123}`。 |

客户端进房、准备、操作、断线恢复沿用 RTG 公共协议。可选的渠道认证、Redis 或 MySQL 按部署环境配置。[RTG 协议](https://github.com/little-gray-big-dream/RTG/blob/f46abc67622ea689fd5d4db359620a28072ddfaa/docs/protocol.md) · [部署配置](https://github.com/little-gray-big-dream/RTG/blob/f46abc67622ea689fd5d4db359620a28072ddfaa/docs/platform.md)
