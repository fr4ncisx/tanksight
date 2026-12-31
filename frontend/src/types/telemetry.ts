export interface FlowBucket {
  bucketStart: string;
  totalInflowM3h: number;
  totalOutflowM3h: number;
  totalInflowLs: number;
  totalOutflowLs: number;
  sampleCount: number;
}

export interface OperatorFlowMetrics {
  range: string;
  latestTotalInflowM3h: number;
  latestTotalOutflowM3h: number;
  latestTotalInflowLs: number;
  latestTotalOutflowLs: number;
  buckets: FlowBucket[];
}

export interface SimulatorState {
  scenario: string;
  targetTankCode: string | null;
  tickMs: number;
  totalTicksExecuted: number;
}
