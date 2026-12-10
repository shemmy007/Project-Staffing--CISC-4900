import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { CheckCircle2, Play } from 'lucide-react';
import {
  applyAction,
  controlShift,
  generateShiftDebrief,
  getActiveShift,
  getShiftHistory,
  injectChaos,
  startShift,
} from './api/shiftApi';
import { ChaosPanel } from './components/ChaosPanel';
import { CommandBar } from './components/CommandBar';
import { DebriefModal } from './components/DebriefModal';
import { VolumeChart, type ChartPoint } from './components/VolumeChart';
import { ZoneRail } from './components/ZoneRail';
import { useShiftStream } from './hooks/useShiftStream';
import type {
  AreaEvaluation,
  EventDto,
  Recommendation,
  ShiftDebriefResponse,
  ShiftTickPayload,
} from './types/shift';
import './App.css';

function formatSimMinute(totalMins: number): string {
  const hrs = String(Math.floor(totalMins / 60)).padStart(2, '0');
  const mins = String(totalMins % 60).padStart(2, '0');
  return hrs + ':' + mins;
}

function formatFinishProjection(
  area: AreaEvaluation,
  remainingMinutes: number
): { main: string; sub: string; color?: string } {
  if (area.status === 'JAMMED' || area.projectedFinishMinutes === null) {
    return {
      main: 'STALLED',
      sub: 'Jammed ' + area.jammedMinutes + 'm — no active drain',
      color: '#f87171',
    };
  }

  const diff = area.projectedFinishMinutes - remainingMinutes;
  let sub = 'On pace with window';
  if (diff > 0) {
    sub = '+' + diff + 'm past sort window';
  } else if (diff < -5) {
    sub = Math.abs(diff) + 'm ahead of window';
  }

  return {
    main: area.projectedFinishMinutes + 'm',
    sub,
    color: diff > 0 ? '#fbbf24' : '#86efac',
  };
}

export default function App() {
  const [tick, setTick] = useState<ShiftTickPayload | null>(null);
  const [selectedCode, setSelectedCode] = useState<string>('');
  const [chaosOpen, setChaosOpen] = useState(false);
  const [showLaunch, setShowLaunch] = useState(false);
  const [initialStaff, setInitialStaff] = useState(60);
  const [totalVolume, setTotalVolume] = useState(68000);
  const [historyByArea, setHistoryByArea] = useState<Record<string, ChartPoint[]>>({});
  const [events, setEvents] = useState<EventDto[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [debriefOpen, setDebriefOpen] = useState(false);
  const [debriefLoading, setDebriefLoading] = useState(false);
  const [debriefError, setDebriefError] = useState<string | null>(null);
  const [debrief, setDebrief] = useState<ShiftDebriefResponse | null>(null);

  const activeShiftIdRef = useRef<number | null>(null);
  const lastStatusRef = useRef<string | null>(null);

  const hydrateHistory = useCallback(async (shiftId: number, includeSnapshots: boolean) => {
    try {
      const history = await getShiftHistory(shiftId);
      setEvents([...history.events].reverse());

      if (includeSnapshots) {
        const grouped: Record<string, ChartPoint[]> = {};
        for (const snap of history.snapshots) {
          if (!grouped[snap.areaCode]) grouped[snap.areaCode] = [];
          const list = grouped[snap.areaCode];
          const last = list[list.length - 1];
          if (last && last.simMinute === snap.simMinute) {
            list[list.length - 1] = {
              simMinute: snap.simMinute,
              remainingVolume: snap.remainingVolume,
            };
          } else {
            list.push({
              simMinute: snap.simMinute,
              remainingVolume: snap.remainingVolume,
            });
          }
        }
        setHistoryByArea(grouped);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load shift history');
    }
  }, []);

  const handleOpenDebrief = useCallback(async (shiftId: number) => {
    setDebriefOpen(true);
    setDebriefLoading(true);
    setDebriefError(null);
    try {
      const report = await generateShiftDebrief(shiftId);
      setDebrief(report);
    } catch (err) {
      setDebriefError(
        err instanceof Error ? err.message : 'Failed to generate AI debrief'
      );
    } finally {
      setDebriefLoading(false);
    }
  }, []);

  const appendTickToSeries = useCallback((payload: ShiftTickPayload) => {
    const simMinute = payload.evaluation.simMinute;
    setHistoryByArea((prev) => {
      const next: Record<string, ChartPoint[]> = { ...prev };
      for (const area of payload.evaluation.areas) {
        const existing = next[area.code] ? [...next[area.code]] : [];
        const point: ChartPoint = {
          simMinute,
          remainingVolume: area.remainingVolume,
        };
        const last = existing[existing.length - 1];
        if (last && last.simMinute === simMinute) {
          existing[existing.length - 1] = point;
        } else {
          existing.push(point);
        }
        next[area.code] = existing;
      }
      return next;
    });
  }, []);

  const handleIncomingTick = useCallback(
    (payload: ShiftTickPayload) => {
      const isNewShift = activeShiftIdRef.current !== payload.shiftId;
      const justCompleted =
        lastStatusRef.current !== 'COMPLETED' && payload.shiftStatus === 'COMPLETED';

      activeShiftIdRef.current = payload.shiftId;
      lastStatusRef.current = payload.shiftStatus;
      setTick(payload);

      setSelectedCode((prev) =>
        prev && payload.evaluation.areas.some((a) => a.code === prev)
          ? prev
          : payload.evaluation.areas[0]?.code ?? ''
      );

      if (isNewShift) {
        setHistoryByArea({});
        appendTickToSeries(payload);
        void hydrateHistory(payload.shiftId, false);
      } else {
        appendTickToSeries(payload);
        if (justCompleted) {
          void hydrateHistory(payload.shiftId, false);
          void handleOpenDebrief(payload.shiftId);
        }
      }
    },
    [appendTickToSeries, handleOpenDebrief, hydrateHistory]
  );

  const { connected } = useShiftStream(handleIncomingTick);

  useEffect(() => {
    getActiveShift()
      .then((active) => {
        if (!active) return;
        activeShiftIdRef.current = active.shiftId;
        lastStatusRef.current = active.shiftStatus;
        setTick(active);
        setSelectedCode(active.evaluation.areas[0]?.code ?? '');
        void hydrateHistory(active.shiftId, true);
      })
      .catch((err: Error) => setError(err.message));
  }, [hydrateHistory]);

  async function handleStartShift(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const started = await startShift(initialStaff, totalVolume);
      activeShiftIdRef.current = started.shiftId;
      lastStatusRef.current = started.shiftStatus;
      setTick(started);
      setSelectedCode(started.evaluation.areas[0]?.code ?? '');
      setHistoryByArea({});
      appendTickToSeries(started);
      setDebrief(null);
      setDebriefError(null);
      setDebriefOpen(false);
      setShowLaunch(false);
      await hydrateHistory(started.shiftId, false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to start shift');
    } finally {
      setBusy(false);
    }
  }

  async function handleControl(
    command: 'PAUSE' | 'RESUME' | 'COMPLETE' | 'SET_SPEED',
    speed?: number
  ) {
    if (!tick) return;
    setBusy(true);
    setError(null);
    try {
      const updated = await controlShift(tick.shiftId, command, speed);
      lastStatusRef.current = updated.shiftStatus;
      setTick(updated);
      if (command !== 'SET_SPEED') {
        await hydrateHistory(updated.shiftId, false);
      }
      if (command === 'COMPLETE') {
        void handleOpenDebrief(updated.shiftId);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Control request failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleChaos(
    type:
      | 'BELT_JAM'
      | 'CLEAR_JAM'
      | 'VOLUME_DROP'
      | 'VOLUME_SPIKE'
      | 'THROUGHPUT_DIP'
      | 'STAFF_DECREASE',
    areaCode?: string,
    magnitude?: number
  ) {
    if (!tick) return;
    setBusy(true);
    setError(null);
    try {
      const updated = await injectChaos(tick.shiftId, type, areaCode, magnitude);
      setTick(updated);
      appendTickToSeries(updated);
      await hydrateHistory(updated.shiftId, false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Chaos injection failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleApplyRecommendation(rec: Recommendation) {
    if (!tick) return;
    setBusy(true);
    setError(null);
    try {
      const updated = await applyAction(
        tick.shiftId,
        rec.type,
        rec.headcount,
        rec.fromArea,
        rec.toArea
      );
      setTick(updated);
      appendTickToSeries(updated);
      await hydrateHistory(updated.shiftId, false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to apply fix');
    } finally {
      setBusy(false);
    }
  }

  if (!tick || showLaunch) {
    return (
      <div className="app-shell">
        <div className="launch-overlay">
          <div className="launch-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h1>Launch Sort Shift</h1>
              <span className="ws-pill">
                <span className={connected ? 'ws-dot live' : 'ws-dot offline'} />
                {connected ? 'LIVE' : 'OFFLINE'}
              </span>
            </div>

            <p>
              Configure starting package handlers and projected sort volume for a
              4-hour (240-minute) simulated sort. Staff and volume distribute across
              Belts 1–5 and Smalls Sort.
            </p>

            {error && <div className="error-banner">{error}</div>}

            <form className="launch-form" onSubmit={handleStartShift}>
              <label className="chaos-field">
                Initial Package Handlers (6 – 500)
                <input
                  className="launch-input"
                  type="number"
                  min={6}
                  max={500}
                  value={initialStaff}
                  onChange={(e) => setInitialStaff(Number(e.target.value))}
                  required
                />
              </label>

              <label className="chaos-field">
                Total Projected Volume (packages)
                <input
                  className="launch-input"
                  type="number"
                  min={100}
                  step={500}
                  value={totalVolume}
                  onChange={(e) => setTotalVolume(Number(e.target.value))}
                  required
                />
              </label>

              <div style={{ display: 'flex', gap: 10, marginTop: 6 }}>
                <button
                  type="submit"
                  className="btn btn-primary"
                  style={{ flex: 1, padding: '10px 14px' }}
                  disabled={busy}
                >
                  <Play size={15} />
                  {busy ? 'Starting...' : 'Start 4-Hour Sort'}
                </button>

                {tick && (
                  <button
                    type="button"
                    className="btn"
                    onClick={() => setShowLaunch(false)}
                  >
                    Cancel
                  </button>
                )}
              </div>
            </form>
          </div>
        </div>
      </div>
    );
  }

  const { evaluation } = tick;
  const selectedArea =
    evaluation.areas.find((a) => a.code === selectedCode) ?? evaluation.areas[0];
  const selectedChartData = selectedArea
    ? historyByArea[selectedArea.code] ?? []
    : [];
  const finish = selectedArea
    ? formatFinishProjection(selectedArea, evaluation.remainingMinutes)
    : null;
  const isCompleted = tick.shiftStatus === 'COMPLETED';

  return (
    <div className="app-shell">
      <CommandBar
        tick={tick}
        connected={connected}
        chaosOpen={chaosOpen}
        busy={busy}
        onToggleChaos={() => setChaosOpen((o) => !o)}
        onControl={handleControl}
        onOpenNewShift={() => setShowLaunch(true)}
        onOpenDebrief={() => void handleOpenDebrief(tick.shiftId)}
      />

      <div className="workspace">
        <ZoneRail
          areas={evaluation.areas}
          selectedCode={selectedArea?.code ?? ''}
          onSelect={setSelectedCode}
        />

        <main className="center-panel">
          {error && <div className="error-banner">{error}</div>}

          {selectedArea && finish && (
            <>
              <div className="zone-header">
                <div>
                  <h2>{selectedArea.name}</h2>
                  <div className="zone-subtitle">
                    {selectedArea.category} · Code: {selectedArea.code} · Status:{' '}
                    <strong>{selectedArea.status}</strong>
                  </div>
                </div>

                <span className={'status-pill ' + selectedArea.alertLevel}>
                  {selectedArea.alertLevel}
                </span>
              </div>

              <section className="kpi-grid">
                <div className="kpi-card">
                  <div className="kpi-label">Remaining Volume</div>
                  <div className="kpi-value">
                    {selectedArea.remainingVolume.toLocaleString()}
                  </div>
                  <div className="kpi-sub">packages left in zone</div>
                </div>

                <div className="kpi-card">
                  <div className="kpi-label">Zone Staffing</div>
                  <div className="kpi-value">
                    {selectedArea.actualStaff} / {selectedArea.requiredStaff}
                  </div>
                  <div className="kpi-sub">
                    Variance:{' '}
                    <strong
                      style={{
                        color:
                          selectedArea.variance < 0
                            ? '#f87171'
                            : selectedArea.variance > 0
                            ? '#fbbf24'
                            : '#86efac',
                      }}
                    >
                      {selectedArea.variance > 0
                        ? '+' + selectedArea.variance + ' surplus'
                        : selectedArea.variance < 0
                        ? selectedArea.variance + ' short'
                        : 'Balanced'}
                    </strong>
                  </div>
                </div>

                <div className="kpi-card">
                  <div className="kpi-label">Effective Throughput</div>
                  <div className="kpi-value">{selectedArea.effectivePph} PPH</div>
                  <div className="kpi-sub">Target: {selectedArea.targetPph} PPH</div>
                </div>

                <div className="kpi-card">
                  <div className="kpi-label">Projected Finish</div>
                  <div className="kpi-value" style={{ color: finish.color }}>
                    {finish.main}
                  </div>
                  <div className="kpi-sub">{finish.sub}</div>
                </div>
              </section>

              <section className="panel-card">
                <div className="panel-card-header">
                  <h3 className="panel-card-title">
                    Actionable Recommendations ({evaluation.recommendations.length})
                  </h3>
                  <span style={{ fontSize: 12, color: '#64748b' }}>
                    Net facility variance:{' '}
                    <strong>
                      {evaluation.netVariance > 0
                        ? '+' + evaluation.netVariance + ' PH'
                        : evaluation.netVariance + ' PH'}
                    </strong>
                  </span>
                </div>

                {evaluation.recommendations.length === 0 ? (
                  <div className="empty-state" style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <CheckCircle2 size={16} color="#22c55e" />
                    All zones are pacing within tolerance. No staffing moves required.
                  </div>
                ) : (
                  <div className="rec-list">
                    {evaluation.recommendations.map((rec, idx) => (
                      <div
                        key={[rec.type, rec.fromArea, rec.toArea ?? 'none', idx].join('-')}
                        className="rec-item"
                      >
                        <div>
                          <span className={'rec-badge ' + rec.type}>
                            {rec.type === 'CUT_LABOR' ? 'CUT LABOR' : 'REALLOCATE'}
                          </span>
                          <span className="rec-reason">{rec.reason}</span>
                        </div>

                        <button
                          className="btn btn-green"
                          disabled={busy || isCompleted}
                          onClick={() => handleApplyRecommendation(rec)}
                        >
                          Apply Fix ({rec.headcount} PH)
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </section>

              <section className="bottom-grid">
                <VolumeChart zoneName={selectedArea.name} data={selectedChartData} />

                <div className="panel-card">
                  <div className="panel-card-header">
                    <h3 className="panel-card-title">
                      Shift Audit Log ({events.length})
                    </h3>
                    <span style={{ fontSize: 12, color: '#64748b' }}>PostgreSQL</span>
                  </div>

                  {events.length === 0 ? (
                    <div className="empty-state">No shift events recorded yet.</div>
                  ) : (
                    <div className="event-list">
                      {events.map((evt) => (
                        <div key={evt.id} className="event-row">
                          <span className="event-time">
                            {formatSimMinute(evt.simMinute)}
                          </span>
                          <div>
                            <span className="event-type">{evt.eventType}</span>
                            <span>{evt.summary}</span>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </section>
            </>
          )}
        </main>
      </div>

      <ChaosPanel
        open={chaosOpen}
        areas={evaluation.areas}
        selectedAreaCode={selectedArea?.code ?? ''}
        disabled={busy || isCompleted}
        onClose={() => setChaosOpen(false)}
        onChaos={handleChaos}
      />

      <DebriefModal
        open={debriefOpen}
        loading={debriefLoading}
        error={debriefError}
        debrief={debrief}
        onClose={() => setDebriefOpen(false)}
        onRegenerate={() => void handleOpenDebrief(tick.shiftId)}
      />
    </div>
  );
}
