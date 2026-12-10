import type {
  ShiftDebriefResponse,
  ShiftHistoryResponse,
  ShiftTickPayload,
} from '../types/shift';

const API_BASE = import.meta.env.DEV
  ? 'http://localhost:8080/api/v1/shifts'
  : '/api/v1/shifts';


async function handleResponse<T>(res: Response): Promise<T> {
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const data = await res.json();
      if (data?.error) message = data.error;
    } catch {
      // Ignore non-JSON error bodies
    }
    throw new Error(message);
  }
  return res.json() as Promise<T>;
}

export async function startShift(
  initialStaff: number,
  totalVolume: number
): Promise<ShiftTickPayload> {
  const res = await fetch(API_BASE, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ initialStaff, totalVolume }),
  });
  return handleResponse<ShiftTickPayload>(res);
}

export async function getActiveShift(): Promise<ShiftTickPayload | null> {
  const res = await fetch(`${API_BASE}/active`);
  if (res.status === 204) return null;
  return handleResponse<ShiftTickPayload>(res);
}

export async function controlShift(
  shiftId: number,
  command: 'PAUSE' | 'RESUME' | 'COMPLETE' | 'SET_SPEED',
  ticksPerSecond?: number
): Promise<ShiftTickPayload> {
  const res = await fetch(`${API_BASE}/${shiftId}/control`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ command, ticksPerSecond }),
  });
  return handleResponse<ShiftTickPayload>(res);
}

export async function injectChaos(
  shiftId: number,
  type:
    | 'BELT_JAM'
    | 'CLEAR_JAM'
    | 'VOLUME_DROP'
    | 'VOLUME_SPIKE'
    | 'THROUGHPUT_DIP'
    | 'STAFF_DECREASE',
  areaCode?: string,
  magnitude?: number
): Promise<ShiftTickPayload> {
  const res = await fetch(`${API_BASE}/${shiftId}/chaos`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ type, areaCode, magnitude }),
  });
  return handleResponse<ShiftTickPayload>(res);
}

export async function applyAction(
  shiftId: number,
  action: 'REALLOCATE' | 'CUT_LABOR',
  count: number,
  fromArea?: string,
  toArea?: string | null
): Promise<ShiftTickPayload> {
  const res = await fetch(`${API_BASE}/${shiftId}/actions/apply`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ action, fromArea, toArea, count }),
  });
  return handleResponse<ShiftTickPayload>(res);
}

export async function getShiftHistory(
  shiftId: number
): Promise<ShiftHistoryResponse> {
  const res = await fetch(`${API_BASE}/${shiftId}/history`);
  return handleResponse<ShiftHistoryResponse>(res);
}
export async function generateShiftDebrief(
  shiftId: number
): Promise<ShiftDebriefResponse> {
  const res = await fetch(API_BASE + '/' + shiftId + '/debrief', {
    method: 'POST',
  });
  return handleResponse<ShiftDebriefResponse>(res);
}
