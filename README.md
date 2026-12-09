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

本地默认连接 `127.0.0.1:3306` 的 `casual_game_dev` 库。首次启动前，用 MySQL 管理账号创建该库，并为业务账号授予该库的 `CREATE`、`SELECT`、`INSERT` 和 `UPDATE` 权限。RTG 在启动时自动建表。

```sql
CREATE DATABASE IF NOT EXISTS casual_game_dev CHARACTER SET utf8mb4;
```

在 `casual-game-server` 根目录打开 PowerShell，使用业务账号运行以下命令。`mvn -v` 应显示 Java 21。

```powershell
$dbAccount = Get-Credential -Message '输入开发库的 MySQL 用户名和密码'
$env:GAME_DB_USER = $dbAccount.UserName
$env:GAME_DB_PASSWORD = $dbAccount.GetNetworkCredential().Password
mvn clean verify
java -jar target/casual-game-server-0.1.0-SNAPSHOT.jar
```

服务默认监听 `9001`，可用环境变量 `SERVER_PORT` 调整。执行本地测试时，可将 `SPRING_PROFILES_ACTIVE` 设为 `test` 并使用独立测试库的账号。GitHub Actions 在干净环境安装上述固定提交的 RTG，再编译和打包业务服务。

## 环境配置

同一个 JAR 支持 `dev`（开发）、`test`（测试）、`pre`（预发布）和 `prod`（生产）。直接启动使用 `dev`。部署时设置 `SPRING_PROFILES_ACTIVE`，也可以用启动参数指定环境，例如启动预发布环境：

```sh
java -jar target/casual-game-server-0.1.0-SNAPSHOT.jar --spring.profiles.active=pre
```

每个 `bootstrap-<环境>.yml` 都列出本环境的 MySQL 连接（`spring.mysql.data`）、HTTP 和 WebSocket 共用的 `server.port`、日志使用的 `config.env` 和 RTG 大厅使用的实例编号 `config.number`。可用 `SERVER_PORT`、`CONFIG_NUMBER` 分别覆盖端口和编号。[测试服配置](src/main/resources/bootstrap-test.yml)

| 环境 | MySQL 地址 | 账号和密码 |
| --- | --- | --- |
| `dev` | 默认 `jdbc:mysql://127.0.0.1:3306/casual_game_dev`，可用 `GAME_DB_URL` 覆盖 | `GAME_DB_USER`、`GAME_DB_PASSWORD` |
| `test` | 默认 `jdbc:mysql://127.0.0.1:3306/casual_game_test`，可用 `GAME_DB_URL` 覆盖 | 同上 |
| `pre`、`prod` | 部署时分别设置本环境的 `GAME_DB_URL` | 同上 |

四个环境都使用 RTG 的 JDBC 存储和 HikariCP 连接池。`rtg_platform_data` 保存大厅版本和大厅配置。黑八的实时球位、回合和胜负判定由房间维护。

`application.yml` 导入公共服务配置和各玩法的默认参数。`bootstrap.yml` 将 `spring.mysql.data` 和实例编号映射到 RTG，并在日志中标出当前环境。[公共服务配置](src/main/resources/bootstrap.yml) · [黑八参数](src/main/resources/games/eight-ball.yml)

## 分层与玩法接入

从一次出杆读黑八代码。`controller/eightball/EightBallController` 收到 `shoot`，交给 `manager/eightball/EightBallManager` 推进球桌和判定回合，客户端收到 `entity/eightball/EightBallView` 快照。单打和双打在 `config/eightball` 中注册。玩法目录走 `GameCatalogController → GameCatalogManager → GameTypeDao`。[前端联调协议](docs/eight-ball-v1.md) · [TypeScript 类型](docs/eight-ball-v1.d.ts)

## 联调入口

| 入口 | 检验方式 |
| --- | --- |
| `GET /api/games` | 返回美式 8 球的单打与双打注册，含 `gameId`、`family`、`minSeats` 和 `maxSeats`。 |
| `GET /ping?pingTime=123` | RTG 的 HTTP 入口返回 `{"pingTime":123}`。 |
| `ws://localhost:9001/ws/v1` | 连接后发 `{"op":"ping","pingTime":123}`，应收到 `{"type":"pong","pingTime":123}`。 |

客户端进房、准备、操作、断线恢复沿用 RTG 公共协议。[RTG 协议](https://github.com/little-gray-big-dream/RTG/blob/9f7f85260315fbd1a9e74cfc27a024d5946a00e4/docs/protocol.md) · [部署配置](https://github.com/little-gray-big-dream/RTG/blob/9f7f85260315fbd1a9e74cfc27a024d5946a00e4/docs/platform.md)
