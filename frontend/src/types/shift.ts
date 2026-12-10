export type AreaStatus = 'RUNNING' | 'JAMMED';
export type AlertLevel = 'GREEN' | 'AMBER' | 'CRITICAL';
export type FacilityStatus = 'ON_PACE' | 'LABOR_LEAK' | 'UNDERSTAFFED';
export type ShiftStatus = 'RUNNING' | 'PAUSED' | 'COMPLETED';
export type RecommendationType = 'REALLOCATE' | 'CUT_LABOR';

export interface AreaEvaluation {
  code: string;
  name: string;
  category: string;
  remainingVolume: number;
  actualStaff: number;
  requiredStaff: number;
  variance: number;
  targetPph: number;
  effectivePph: number;
  status: AreaStatus;
  jammedMinutes: number;
  projectedFinishMinutes: number | null;
  alertLevel: AlertLevel;
}

export interface Recommendation {
  type: RecommendationType;
  fromArea: string;
  toArea: string | null;
  headcount: number;
  reason: string;
}

export interface ShiftEvaluation {
  simMinute: number;
  remainingMinutes: number;
  totalRemainingVolume: number;
  totalActualStaff: number;
  totalRequiredStaff: number;
  netVariance: number;
  facilityStatus: FacilityStatus;
  areas: AreaEvaluation[];
  recommendations: Recommendation[];
}

export interface ShiftTickPayload {
  shiftId: number;
  shiftStatus: ShiftStatus;
  ticksPerSecond: number;
  evaluation: ShiftEvaluation;
}

export interface SnapshotDto {
  simMinute: number;
  areaCode: string;
  areaName: string;
  remainingVolume: number;
  actualStaff: number;
  requiredStaff: number;
  effectivePph: number;
  areaStatus: string;
  jammedMins: number;
}

export interface EventDto {
  id: number;
  simMinute: number;
  areaCode: string | null;
  eventType: string;
  summary: string;
  createdAt: string;
}

export interface ShiftHistoryResponse {
  shiftId: number;
  snapshots: SnapshotDto[];
  events: EventDto[];
}
export interface ShiftDebriefResponse {
  shiftId: number;
  source: string;
  model: string;
  generatedAt: string;
  performanceGrade: string;
  headline: string;
  executiveSummary: string;
  keyBottlenecks: string[];
  staffingOpportunities: string[];
  nextShiftActions: string[];
}
