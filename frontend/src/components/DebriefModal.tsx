import {
  AlertTriangle,
  CheckCircle2,
  RefreshCw,
  Sparkles,
  TrendingUp,
  X,
} from 'lucide-react';
import type { ShiftDebriefResponse } from '../types/shift';

interface DebriefModalProps {
  open: boolean;
  loading: boolean;
  error: string | null;
  debrief: ShiftDebriefResponse | null;
  onClose: () => void;
  onRegenerate: () => void;
}

function getGradeClass(grade: string): string {
  if (grade.startsWith('A')) return 'grade-badge grade-a';
  if (grade.startsWith('B')) return 'grade-badge grade-b';
  return 'grade-badge grade-c';
}

export function DebriefModal({
  open,
  loading,
  error,
  debrief,
  onClose,
  onRegenerate,
}: DebriefModalProps) {
  if (!open) return null;

  const isClaude = debrief?.source === 'CLAUDE';

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div className="modal-title-group">
            <Sparkles size={18} color="#60a5fa" />
            <div>
              <h2>Executive Shift Debrief</h2>
              {debrief && (
                <div className="modal-subtitle">
                  Shift #{debrief.shiftId} · Model: {debrief.model}
                </div>
              )}
            </div>
          </div>

          <div className="command-group">
            {debrief && (
              <span className={isClaude ? 'source-pill claude' : 'source-pill fallback'}>
                {isClaude ? 'CLAUDE AI' : 'LOCAL ANALYTICS'}
              </span>
            )}
            <button className="btn" style={{ padding: '5px 8px' }} onClick={onClose}>
              <X size={16} />
            </button>
          </div>
        </div>

        <div className="modal-body">
          {loading && (
            <div className="debrief-loading">
              <RefreshCw size={22} className="spin-icon" color="#60a5fa" />
              <div>Analyzing PostgreSQL shift snapshots and audit events...</div>
            </div>
          )}

          {!loading && error && (
            <div className="error-banner">{error}</div>
          )}

          {!loading && debrief && (
            <>
              <div className="debrief-hero">
                <div className={getGradeClass(debrief.performanceGrade)}>
                  {debrief.performanceGrade}
                </div>
                <div>
                  <div className="debrief-headline">{debrief.headline}</div>
                  <p className="debrief-summary">{debrief.executiveSummary}</p>
                </div>
              </div>

              <div className="debrief-sections">
                <div className="debrief-box">
                  <div className="debrief-box-title bottleneck">
                    <AlertTriangle size={14} />
                    Key Bottlenecks
                  </div>
                  <ul className="debrief-list">
                    {debrief.keyBottlenecks.map((item, idx) => (
                      <li key={'b-' + idx}>{item}</li>
                    ))}
                  </ul>
                </div>

                <div className="debrief-box">
                  <div className="debrief-box-title opportunity">
                    <TrendingUp size={14} />
                    Staffing & Labor Opportunities
                  </div>
                  <ul className="debrief-list">
                    {debrief.staffingOpportunities.map((item, idx) => (
                      <li key={'o-' + idx}>{item}</li>
                    ))}
                  </ul>
                </div>

                <div className="debrief-box">
                  <div className="debrief-box-title action">
                    <CheckCircle2 size={14} />
                    Next-Shift Actions
                  </div>
                  <ul className="debrief-list">
                    {debrief.nextShiftActions.map((item, idx) => (
                      <li key={'a-' + idx}>{item}</li>
                    ))}
                  </ul>
                </div>
              </div>
            </>
          )}
        </div>

        <div className="modal-footer">
          <button className="btn" disabled={loading} onClick={onRegenerate}>
            <RefreshCw size={14} />
            Regenerate Debrief
          </button>
          <button className="btn btn-primary" onClick={onClose}>
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
