import { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Flame,
  TrendingDown,
  TrendingUp,
  UserMinus,
  Wrench,
  X,
  Zap,
} from 'lucide-react';
import type { AreaEvaluation } from '../types/shift';

interface ChaosPanelProps {
  open: boolean;
  areas: AreaEvaluation[];
  selectedAreaCode: string;
  disabled: boolean;
  onClose: () => void;
  onChaos: (
    type:
      | 'BELT_JAM'
      | 'CLEAR_JAM'
      | 'VOLUME_DROP'
      | 'VOLUME_SPIKE'
      | 'THROUGHPUT_DIP'
      | 'STAFF_DECREASE',
    areaCode?: string,
    magnitude?: number
  ) => void;
}

export function ChaosPanel({
  open,
  areas,
  selectedAreaCode,
  disabled,
  onClose,
  onChaos,
}: ChaosPanelProps) {
  const [targetCode, setTargetCode] = useState(selectedAreaCode);

  useEffect(() => {
    setTargetCode(selectedAreaCode);
  }, [selectedAreaCode]);

  if (!open) return null;

  const targetArea = areas.find((a) => a.code === targetCode) ?? areas[0];
  const isJammed = targetArea?.status === 'JAMMED';

  return (
    <aside className="chaos-drawer">
      <div className="chaos-header">
        <h3 className="chaos-title">
          <Zap size={16} />
          Chaos Panel
        </h3>
        <button className="btn" style={{ padding: '4px 8px' }} onClick={onClose}>
          <X size={15} />
        </button>
      </div>

      <label className="chaos-field">
        Target Sort Zone
        <select
          className="chaos-select"
          value={targetCode}
          onChange={(e) => setTargetCode(e.target.value)}
        >
          {areas.map((area) => (
            <option key={area.code} value={area.code}>
              {area.name} ({area.status})
            </option>
          ))}
        </select>
      </label>

      <div className="chaos-section-label">Equipment & Flow</div>
      <div className="chaos-actions">
        <button
          className="btn btn-danger"
          disabled={disabled || isJammed}
          onClick={() => onChaos('BELT_JAM', targetCode)}
        >
          <Flame size={14} />
          Jam {targetArea?.name}
        </button>

        <button
          className="btn btn-green"
          disabled={disabled || !isJammed}
          onClick={() => onChaos('CLEAR_JAM', targetCode)}
        >
          <CheckCircle2 size={14} />
          Clear Jam on {targetArea?.name}
        </button>

        <button
          className="btn btn-amber"
          disabled={disabled || isJammed}
          onClick={() => onChaos('THROUGHPUT_DIP', targetCode, 30)}
        >
          <Wrench size={14} />
          Dip Throughput (-30% PPH)
        </button>
      </div>

      <div className="chaos-section-label">Volume & Staffing</div>
      <div className="chaos-actions">
        <button
          className="btn btn-amber"
          disabled={disabled}
          onClick={() => onChaos('VOLUME_SPIKE', targetCode, 1500)}
        >
          <TrendingUp size={14} />
          Volume Spike (+1,500 pkgs)
        </button>

        <button
          className="btn btn-danger"
          disabled={disabled}
          onClick={() => onChaos('STAFF_DECREASE', targetCode, 2)}
        >
          <UserMinus size={14} />
          Remove 2 Handlers (-2 PH)
        </button>

        <button
          className="btn"
          disabled={disabled}
          onClick={() => onChaos('VOLUME_DROP', targetCode, 20)}
        >
          <TrendingDown size={14} />
          Zone Volume Drop (-20%)
        </button>
      </div>

      <div className="chaos-section-label">Facility-Wide</div>
      <div className="chaos-actions">
        <button
          className="btn btn-amber"
          disabled={disabled}
          onClick={() => onChaos('VOLUME_DROP', undefined, 15)}
        >
          <TrendingDown size={14} />
          Facility Volume Drop (-15%)
        </button>
      </div>
    </aside>
  );
}
