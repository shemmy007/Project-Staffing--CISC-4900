import { Activity, Pause, Play, Plus, Sparkles, Square, Zap } from 'lucide-react';
import type { ShiftTickPayload } from '../types/shift';

interface CommandBarProps {
  tick: ShiftTickPayload;
  connected: boolean;
  chaosOpen: boolean;
  busy: boolean;
  onToggleChaos: () => void;
  onControl: (
    command: 'PAUSE' | 'RESUME' | 'COMPLETE' | 'SET_SPEED',
    speed?: number
  ) => void;
  onOpenNewShift: () => void;
  onOpenDebrief: () => void;
}

function formatClock(totalMins: number): string {
  const hrs = String(Math.floor(totalMins / 60)).padStart(2, '0');
  const mins = String(totalMins % 60).padStart(2, '0');
  return hrs + ':' + mins;
}

const SPEEDS = [1, 2, 5, 10];

export function CommandBar({
  tick,
  connected,
  chaosOpen,
  busy,
  onToggleChaos,
  onControl,
  onOpenNewShift,
  onOpenDebrief,
}: CommandBarProps) {
  const { evaluation, shiftStatus, ticksPerSecond, shiftId } = tick;
  const isRunning = shiftStatus === 'RUNNING';
  const isCompleted = shiftStatus === 'COMPLETED';
  const totalDuration = evaluation.simMinute + evaluation.remainingMinutes;

  return (
    <header className="command-bar">
      <div className="command-group">
        <div className="brand-mark">
          <Activity size={18} color="#3b82f6" />
          <span>Ops Pacing</span>
        </div>

        <span className="ws-pill">
          <span className={connected ? 'ws-dot live' : 'ws-dot offline'} />
          {connected ? 'LIVE · #' + shiftId : 'OFFLINE'}
        </span>

        <div className="clock-box">
          {formatClock(evaluation.simMinute)}
          <span className="clock-sub">/ {formatClock(totalDuration)}</span>
        </div>

        <button
          className="btn btn-primary"
          disabled={busy || isCompleted}
          onClick={() => onControl(isRunning ? 'PAUSE' : 'RESUME')}
        >
          {isRunning ? <Pause size={14} /> : <Play size={14} />}
          {isRunning ? 'Pause' : 'Resume'}
        </button>

        <div className="speed-group" aria-label="Simulation speed">
          {SPEEDS.map((speed) => (
            <button
              key={speed}
              className={ticksPerSecond === speed ? 'speed-btn active' : 'speed-btn'}
              disabled={busy || isCompleted}
              onClick={() => onControl('SET_SPEED', speed)}
            >
              {speed}x
            </button>
          ))}
        </div>

        {!isCompleted && (
          <button
            className="btn btn-danger"
            disabled={busy}
            onClick={() => onControl('COMPLETE')}
          >
            <Square size={13} />
            End Shift
          </button>
        )}

        <button className="btn" disabled={busy} onClick={onOpenNewShift}>
          <Plus size={14} />
          New Shift
        </button>
      </div>

      <div className="command-group">
        <div style={{ fontSize: 13, color: '#cbd5e1', fontVariantNumeric: 'tabular-nums' }}>
          <strong>{evaluation.totalActualStaff}</strong> / {evaluation.totalRequiredStaff} PH
          <span style={{ color: '#64748b', margin: '0 8px' }}>|</span>
          <strong>{evaluation.totalRemainingVolume.toLocaleString()}</strong> pkgs left
        </div>

        <span className={'status-pill ' + evaluation.facilityStatus}>
          {evaluation.facilityStatus.replace('_', ' ')}
        </span>

        <button
          className={isCompleted ? 'btn btn-primary' : 'btn'}
          disabled={busy}
          onClick={onOpenDebrief}
        >
          <Sparkles size={14} />
          AI Debrief
        </button>

        <button
          className={chaosOpen ? 'btn btn-amber' : 'btn'}
          onClick={onToggleChaos}
        >
          <Zap size={14} />
          Chaos Panel
        </button>
      </div>
    </header>
  );
}
