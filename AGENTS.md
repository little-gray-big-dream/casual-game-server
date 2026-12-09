# 休闲游戏业务服务开发约定

本仓库用 Java 实现具体玩法，通过 Maven 引入 RTG。房间、匹配、准备、输入序号、暂停和重连复用 RTG 公共协议。游戏负责自己的动作、规则、逐房间的状态和胜负判定。渠道接入中台另行规划。

沿用 `fishing` 的 Maven 组织名 `com.maple`。业务代码使用 `com.maple.game.casual` 根包，框架类从 `com.maple.rtg` 导入。

业务服务用 Spring Profile 区分 `dev`、`test`、`pre`、`pro`，本地默认 `dev`。每个 `bootstrap-<环境>.yml` 定义 MySQL 连接、服务端口、日志环境、大厅配置编号和 Nacos 命名空间。Nacos 和 MySQL 默认连接服务所在机器的 `127.0.0.1`，数据库账号和密码由环境变量提供。所有环境共用一份 JAR。

## 新玩法放在哪里

沿用 `fishing` 的分包方式。顶层按职责划分，同一玩法在各层使用相同的小写子包名。黑八使用 `eightball`。

| 位置 | 放什么 |
| --- | --- |
| `controller/<玩法>` | 接收 RTG 转发的动作，解析协议，调用对应的 Manager。黑八的入口是 `EightBallController.input()`。 |
| `manager/<玩法>` | 对局流程、规则计算、计时和结算。黑八的 `EightBallManager` 管轮次，`PoolTable` 模拟球桌，`EightBallRules` 判犯规和胜负。 |
| `entity/<玩法>` | 玩法模型、状态快照和领域枚举。黑八发给前端的 `state.game` 对应 `EightBallView`。 |
| `config/<玩法>` | 注册 RTG 的 `GameType`，绑定玩法配置。每个房间通过工厂取得独立的玩法实例。 |
| `dao` | 读取或写入业务数据。存在玩法专属的数据访问需求时使用 `dao/<玩法>`。 |

跨玩法的代码直接放在相应职责包。游戏目录的调用顺序为 `GameCatalogController → GameCatalogManager → GameTypeDao`。新增玩法只创建实际有代码的包。

## 枚举、常量和配置

- 玩法模式、动作、阶段、花色、犯规、结果和错误码等有限集合使用 Java `enum`。在协议入口把前端传值映射成枚举，出站时保留前端协议约定的值。
- 玩法参数按游戏维护在 Nacos 中。黑八从当前环境的命名空间读取 `eight-ball.yml`，Group 使用环境名（`dev`、`test`、`pre` 或 `pro`）。`games.eight-ball` 经 `EightBallSettings` 在启动时校验。仓库 `config/nacos/` 保存首次发布用的模板。调整运行参数后，在对应环境发布并重启服务。[黑八配置模板](config/nacos/eight-ball.yml)
- 由游戏定义或协议固定的值使用有含义的名称，例如黑八球号、协议版本和击球力度范围。业务分支通过枚举或具名常量表达含义。坐标、单位、字段或枚举值涉及前端时，同步维护 `docs` 中的联调文档与 TypeScript 声明。

## 本地验证与 Git

测试代码和测试资源放在 `src/test/`，只在开发机维护。该目录已加入 `.gitignore`。在本地运行 `mvn clean verify` 执行已有测试并打包。提交前使用 `git ls-files -- src/test/` 检查，预期输出为空。GitHub 的干净检出负责验证生产代码编译和打包。
