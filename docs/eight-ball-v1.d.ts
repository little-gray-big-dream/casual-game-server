/** WebSocket /ws/v1. Coordinates are table units, angles are clockwise degrees. */
export type EightBallGameId = "eight-ball-1v1" | "eight-ball-2v2";
export type Group = "OPEN" | "SOLIDS" | "STRIPES";
export type Stage = "AIMING" | "BALL_IN_HAND" | "ROLLING" | "FINISHED";
export type Outcome = "CONTINUE" | "PASS" | "FOUL" | "RERACK" | "RERACK_FOUL" | "WIN" | "LOSS";
export type Foul = "SCRATCH" | "NO_CONTACT" | "WRONG_FIRST_BALL" | "ILLEGAL_BREAK" | "NO_RAIL" | "SHOT_CLOCK";
export type EightBallAction =
  | { type: "aim"; turnId: number; angleDeg: number }
  | { type: "shoot"; turnId: number; angleDeg: number; power: number }
  | { type: "placeCue"; turnId: number; x: number; y: number };

export interface Input {
  op: "input";
  seq: number;
  action: EightBallAction;
}

export interface Ball {
  id: number;
  x: number;
  y: number;
  pocketed: boolean;
}

export interface ShotResult {
  turnId: number;
  seat: number;
  outcome: Outcome;
  foul: Foul | null;
  firstContact: number | null;
  pocketed: number[];
}

export interface EightBallView {
  version: 1;
  frame: number;
  turnId: number;
  stage: Stage;
  activeSeat: number;
  remainingMs: number;
  opening: boolean;
  aimDeg: number;
  groups: [Group, Group];
  winnerTeam: 0 | 1 | null;
  balls: Ball[];
  lastResult: ShotResult | null;
}

export interface EightBallState {
  type: "state";
  room: string;
  gameId: EightBallGameId;
  mode: "TURN_BASED";
  phase: "WAITING" | "PLAYING" | "FINISHED";
  paused: boolean;
  end: "COMPLETED" | "LEFT" | "TIMEOUT" | "CLOSED" | null;
  you: number;
  lastSeq: number;
  seats: ({ online: boolean; ready: boolean } | null)[];
  game: EightBallView | null;
}
