# casual-game-server

基于 RTG 的多人休闲游戏业务服务，打包为独立的可执行 JAR。RTG Starter 提供房间、匹配、会话和网络入口。

新增玩法时，分包、枚举、配置和本地测试遵循[项目开发约定](AGENTS.md)。

## 技术栈与版本

| 用途 | 组件和版本 |
| --- | --- |
| 业务服务与框架 | `casual-game-server 0.1.0-SNAPSHOT`，RTG Starter `0.3.0` |
| 构建与运行 | Java `21`，本地验证使用 JDK `21.0.8`、Maven `3.9.11` |
| HTTP 和 WebSocket | Spring Boot `3.5.16`、Spring WebSocket `6.2.19`、内嵌 Tomcat `10.1.55`、Jackson Databind `2.21.4` |
| MySQL | HikariCP `6.3.3`、MySQL Connector/J `9.7.0`，联调使用 MySQL Server `8.0.44` |
| Nacos 配置中心 | Spring Cloud Alibaba Nacos Config `2025.0.0.0`、Nacos Client `3.0.3`，联调使用 Nacos Server `2.5.2` |

## 本地启动

本项目依赖 `com.maple:rtg-spring-boot-starter:0.3.0`。首次在新机器构建时，先将 RTG 安装到同一个 Maven 本地仓库。从本项目的上级目录执行以下命令，已有对应版本的开发机可直接构建业务服务。

```sh
git clone https://github.com/little-gray-big-dream/RTG.git
git -C RTG checkout 9f7f85260315fbd1a9e74cfc27a024d5946a00e4
mvn -f RTG/pom.xml clean install
```

本地默认连接 `127.0.0.1:3306` 的 `casual_game_dev` 库。首次启动前，用 MySQL 管理账号创建该库，并为业务账号授予该库的 `CREATE`、`SELECT`、`INSERT` 和 `UPDATE` 权限。RTG 在启动时自动建表。

```sql
CREATE DATABASE IF NOT EXISTS casual_game_dev CHARACTER SET utf8mb4;
```

首次部署时，在游戏服务所在服务器上打开 Nacos 控制台 `http://127.0.0.1:8848/nacos`。创建下表中部署环境对应的命名空间，**命名空间 ID** 填表中给出的值。在该空间创建 `eight-ball.yml`，Group 填当前环境名（`dev`、`test`、`pre` 或 `pro`），格式选 `YAML`，粘贴初始参数并发布。Nacos 启用鉴权时，通过 `NACOS_USERNAME` 和 `NACOS_PASSWORD` 提供读取配置的账号。[黑八初始参数](config/nacos/eight-ball.yml)

在 `casual-game-server` 根目录打开 PowerShell，使用数据库业务账号运行以下命令。`mvn -v` 应显示 Java 21。

```powershell
$dbAccount = Get-Credential -Message '输入开发库的 MySQL 用户名和密码'
$env:GAME_DB_USER = $dbAccount.UserName
$env:GAME_DB_PASSWORD = $dbAccount.GetNetworkCredential().Password
mvn clean verify
java -jar target/casual-game-server-0.1.0-SNAPSHOT.jar
```

服务默认监听 `9001`，可用环境变量 `SERVER_PORT` 调整。执行本地测试时，可将 `SPRING_PROFILES_ACTIVE` 设为 `test` 并使用独立测试库的账号。GitHub Actions 在干净环境安装上述固定提交的 RTG，再编译和打包业务服务。

## 环境配置

同一个 JAR 支持 `dev`（开发）、`test`（测试）、`pre`（预发布）和 `pro`（生产）。直接启动使用 `dev`。部署时设置 `SPRING_PROFILES_ACTIVE`，也可以用启动参数指定生产环境。

```sh
java -jar target/casual-game-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=pro
```

每个 `bootstrap-<环境>.yml` 指定 Nacos 命名空间及分组、MySQL 连接、HTTP 和 WebSocket 共用的 `server.port`、日志环境 `config.env` 及大厅配置编号 `config.number`。[生产配置](src/main/resources/bootstrap-pro.yml)

四个环境默认连接游戏服所在服务器的 Nacos `127.0.0.1:8848` 和 MySQL `127.0.0.1:3306`。MySQL 凭据通过 `GAME_DB_USER`、`GAME_DB_PASSWORD` 注入，已有数据库可通过 `GAME_DB_URL` 指定。

| 环境 / Nacos Group | Nacos 命名空间 ID | 默认 MySQL 库名 |
| --- | --- | --- |
| `dev` | `casual-game-dev` | `casual_game_dev` |
| `test` | `casual-game-test` | `casual_game_test` |
| `pre` | `casual-game-pre` | `casual_game_pre` |
| `pro` | `casual-game-pro` | `casual_game_pro` |

四个环境都使用 RTG 的 JDBC 存储和 HikariCP 连接池。`rtg_platform_data` 保存大厅版本和大厅配置。黑八的实时球位、回合和胜负判定由房间维护。

黑八的回合时长、帧间隔、球桌、物理参数和球阵由 Nacos 提供。修改后在对应环境发布，再重启游戏服生效。缺少有效的黑八配置时服务启动失败。

## 分层与玩法接入

从一次出杆读黑八代码。`controller/eightball/EightBallController` 收到 `shoot`，交给 `manager/eightball/EightBallManager` 推进球桌和判定回合，客户端收到 `entity/eightball/EightBallView` 快照。单打和双打在 `config/eightball` 中注册。玩法目录走 `GameCatalogController → GameCatalogManager → GameTypeDao`。[前端联调协议](docs/eight-ball-v1.md) · [TypeScript 类型](docs/eight-ball-v1.d.ts)

## 联调入口

| 入口 | 检验方式 |
| --- | --- |
| `GET /api/games` | 返回美式 8 球的单打与双打注册，含 `gameId`、`family`、`minSeats` 和 `maxSeats`。 |
| `GET /ping?pingTime=123` | RTG 的 HTTP 入口返回 `{"pingTime":123}`。 |
| `ws://127.0.0.1:9001/ws/v1` | 在服务所在机器联调。连接后发 `{"op":"ping","pingTime":123}`，应收到 `{"type":"pong","pingTime":123}`。 |

客户端进房、准备、操作、断线恢复沿用 RTG 公共协议。[RTG 协议](https://github.com/little-gray-big-dream/RTG/blob/9f7f85260315fbd1a9e74cfc27a024d5946a00e4/docs/protocol.md) · [部署配置](https://github.com/little-gray-big-dream/RTG/blob/9f7f85260315fbd1a9e74cfc27a024d5946a00e4/docs/platform.md)
