# 美式 8 球前端联调协议 v1

业务服务提供 `eight-ball-1v1`（2 人）和 `eight-ball-2v2`（4 人）。两种玩法都通过 RTG 的 `/ws/v1` 交换 UTF-8 JSON 文本消息，每个 WebSocket 消息承载一个对象。前端提交玩家意图，服务端给出每个球的位置、出杆权和最终赛果。字段定义可直接导入前端工程。[TypeScript 类型](eight-ball-v1.d.ts)

## 从本地服务打出第一杆

按仓库 README 启动 JAR。在游戏服所在机器上打开两个独立的 WebSocket 连接到 `ws://127.0.0.1:9001/ws/v1`，可直接用匿名座位联调。跨机器联调时使用前端可达的游戏服地址。

| 顺序 | 谁发 | 消息或操作 |
| --- | --- | --- |
| 1 | A | `{"op":"create","game":"eight-ball-1v1"}` |
| 2 | 服务端 → A | `{"type":"joined","room":"123456","you":0,"token":"..."}`。保存实际 `room` 和私有 `token`，等待大厅状态。 |
| 3 | B | `{"op":"join","room":"123456"}`，使用 A 收到的房号。B 收到自己的 `joined` 和私有令牌。 |
| 4 | A、B 各自发送 | `{"op":"ready"}`。双方收到 `state.phase="PLAYING"`，`game.activeSeat=0`、`game.turnId=1`。 |
| 5 | A | `{"op":"input","seq":1,"action":{"type":"shoot","turnId":1,"angleDeg":0,"power":1}}` |
| 6 | 服务端 → 全房 | `game.stage` 进入 `ROLLING`，连续推送整桌快照。停球时读 `game.lastResult`，按新快照中的 `activeSeat` 和 `stage` 启用控件。 |

匹配可用 `{"op":"match","game":"eight-ball-1v1"}` 替代建房和加入。双打换用 `eight-ball-2v2`，四个客户端各占一座并准备。所有座位均从 0 计数，队伍号为 `seat % 2`。座位 0 和 2 为队友，1 和 3 为队友。等待阶段 `game` 为 `null`，可用 `seats` 渲染大厅。

## 出杆、瞄准与自由球

所有动作走同一个 `input` 信封。`seq` 是本座位在本房间的输入序号，从 1 开始。`turnId` 取自当前快照，是本次出杆机会的编号，即使同队连杆也会更新。前端每次最多留一个未确认的输入。

| `action.type` | 字段及范围 | 允许阶段 | 前端行为 |
| --- | --- | --- | --- |
| `aim` | `angleDeg` 为 `[0,360)` 的数值 | `AIMING` | 可选。广播瞄准方向供对手显示。拖动时本地预览，合并尚未发送的预览。 |
| `shoot` | `angleDeg` 同上，`power` 为 `[0.01,1]` | `AIMING` | 按松开球杆时的方向、力度出杆。可直接击球，成功后锁住输入。 |
| `placeCue` | `x`、`y` 为母球圆心的球桌坐标 | `BALL_IN_HAND` | 自由球方选点并确认。排除越界、袋口和与其他在桌球重叠的位置。成功后进入 `AIMING`，沿用当前 `turnId` 和剩余时间。 |

只有 `phase="PLAYING"`、`paused=false` 且 `you === game.activeSeat` 的客户端可以操作。对手、队友和滚动中的客户端按快照播放动画。

```json
{"op":"input","seq":1,"action":{"type":"placeCue","turnId":2,"x":300,"y":200}}
```

```json
{"op":"input","seq":2,"action":{"type":"aim","turnId":2,"angleDeg":32.5}}
```

```json
{"op":"input","seq":3,"action":{"type":"shoot","turnId":2,"angleDeg":32.5,"power":0.78}}
```

## 球桌与快照

本节数值对应黑八的初始配置。运行时以服务启动时从当前 Nacos 命名空间及环境同名 Group 读取的 `eight-ball.yml` 为准。联调环境调整桌面几何参数时，应同步前端的球桌尺寸和袋口。倒计时始终读取 `remainingMs`。[初始配置模板](../config/nacos/eight-ball.yml)

球桌有效区域为 `1000 × 500`，原点在左上，向右为 `+x`，向下为 `+y`。`0°` 向右，`90°` 向下。建议前端等比缩放球桌，对触摸点做逆变换后再提交。球半径为 11，六个袋心为 `x ∈ {0,500,1000}` 和 `y ∈ {0,500}` 的组合，入袋判定半径为 23。初始母球位于 `(250,250)`，三角形球阵尖端位于 `(750,250)`。使用服务端下发的球阵直接摆球。

| `state.game` 字段 | 定义 |
| --- | --- |
| `version`、`frame` | 业务协议版本 `1`、本局已推进的逻辑帧数。目标每 100 ms 一帧，滚动时每帧做 24 次物理子步。输入和重连也可触发同一 `frame` 的新快照，按 WebSocket 接收顺序应用。 |
| `turnId`、`activeSeat` | 本次出杆机会和出杆人。结算记录里的 `turnId` 指刚结束的一杆。 |
| `stage`、`remainingMs` | `AIMING` 瞄准，`BALL_IN_HAND` 摆球，`ROLLING` 滚动，`FINISHED` 正常结束。操作阶段合计 30 秒逻辑时间，滚动与正常结束时为 0。掉线暂停期间以服务器为准。 |
| `opening`、`aimDeg` | 当前是否为开球，以及最新瞄准或出杆方向。 |
| `groups`、`winnerTeam` | 两队花色，依次为队 0、队 1。取值 `OPEN`、`SOLIDS` 或 `STRIPES`。正常决胜后 `winnerTeam` 为 0 或 1，判胜前为 `null`。 |
| `balls` | 完整 16 球数组，按 `id` 升序。每球含 `id,x,y,pocketed`。0 为白球，1–7 为全色，8 为黑八，9–15 为花色。入袋后保留数组项，按 `pocketed` 隐藏。摆回白球或重摆球阵后恢复显示。 |
| `lastResult` | 开局为 `null`。其后保留最近一杆的 `turnId,seat,outcome,foul,firstContact,pocketed`。白球无首次碰球时 `firstContact=null`，`pocketed` 按服务端记录顺序保存球号。按 `turnId` 去重播放判罚。 |

服务端模拟中心击球、球间碰撞、库边反弹、减速与入袋。前端可缓存相邻两帧做位置插值。收到重连、自由球摆放或重摆球阵快照时应立即校准整桌。当前协议使用平面中心击球，仅提交方向和力度。

## 判定与胜负

下列规则是本服务 v1 的联调约定。参考试玩页可核实两个模式，以下细则由本服务定义。

1. 0 座先开。开球进普通球且无犯规，本队继续，花色仍开放。开球无球入袋时，须至少有四颗不同目标球碰库。普通开球犯规后球阵保留，对手获得全桌自由球。开球打进黑八则重摆，合法开球由本队重开，同时犯规由对手重开。
2. 开球后，第一次合法进普通球时定色；同杆进两色时按首次入袋的普通球定色。合法进己方球可续杆。犯规时已入袋的普通球保留。双打时一队每获得下一杆，轮到该队的另一人，包括进球续杆。
3. 开放球桌须先碰普通球。定色后须先碰己方球，本组已清空才可先碰 8 号。碰球后须有球入袋或有球碰库。无接触、先碰错球、白球入袋或超时都给对手全桌自由球。摆球和瞄准共用倒计时。
4. 出杆前已经清空本组，合法打进黑八即获胜，任意袋口有效。提前打进黑八、最后一颗己方球与黑八同杆入袋、黑八与白球同落均判负。结算以 `phase="FINISHED"`、`end="COMPLETED"` 和 `game.winnerTeam` 为准。

| `lastResult.outcome` | 含义 |
| --- | --- |
| `CONTINUE` / `PASS` | 本队续杆 / 换队 |
| `FOUL` | 对手自由球。`foul` 为 `SCRATCH`（白球落袋）、`NO_CONTACT`、`WRONG_FIRST_BALL`、`ILLEGAL_BREAK`、`NO_RAIL` 或 `SHOT_CLOCK` |
| `RERACK` / `RERACK_FOUL` | 开球进黑八，本队 / 对方重开 |
| `WIN` / `LOSS` | 出杆人所在队获胜 / 负。`winnerTeam` 始终是胜方队号。提前进黑八可直接判负，此时 `foul` 允许为 `null` |

## 重连、退出与报错

- 匿名联调断线后，在 60 秒保座期内使用新连接发送 `{"op":"resume","room":"123456","token":"此前收到的座位令牌"}`。等待自己的 `joined`、`state`，根据 `lastSeq` 和 `game.turnId` 恢复。任一座位掉线，普通对局会暂停，滚动和倒计时一起冻结。
- `lastSeq` 是服务端已接受的本座位最后一个输入。重发已接受的 `seq` 只返回快照。若 `lastSeq` 尚未推进，且阶段和杆次仍允许，可用原 `seq` 重发。跳号返回 `INVALID_SEQ`。被拒绝的输入不消耗 `seq`。
- `{"op":"leave"}` 主动离房。对局中有人主动离开或掉线超过保座期时，房间以 `LEFT` 或 `TIMEOUT` 结束，前端应优先显示房间结束原因。框架中止时 `game` 可保留最后业务阶段，`winnerTeam` 可为空。
- 错误形如 `{"type":"error","code":"INVALID_PLACEMENT"}`，只发给提交方。`NOT_YOUR_TURN` 表示座位无出杆权；`STALE_TURN` 表示杆次已变；`WRONG_STAGE` 表示该操作与阶段不符；`BAD_ACTION` 表示动作、方向、力度或数值类型无效；`INVALID_PLACEMENT` 表示需重新选点。`ROOM_INACTIVE` 表示对局暂停或已结束。显示错误后继续消费快照。

基础房间命令及带账号的会话恢复流程见 [RTG 公共协议](https://github.com/little-gray-big-dream/RTG/blob/9f7f85260315fbd1a9e74cfc27a024d5946a00e4/docs/protocol.md)。
