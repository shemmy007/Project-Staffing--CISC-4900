import { AlertTriangle } from 'lucide-react';
import type { AreaEvaluation } from '../types/shift';

interface ZoneRailProps {
  areas: AreaEvaluation[];
  selectedCode: string;
  onSelect: (code: string) => void;
}

export function ZoneRail({ areas, selectedCode, onSelect }: ZoneRailProps) {
  return (
    <aside className="zone-rail">
      <h3 className="rail-title">Live Sort Zones ({areas.length})</h3>
      {areas.map((area) => {
        const varianceLabel =
          area.variance > 0 ? `+${area.variance}` : `${area.variance}`;

        return (
          <button
            key={area.code}
            className={`zone-card alert-${area.alertLevel} ${
              area.code === selectedCode ? 'selected' : ''
            }`}
            onClick={() => onSelect(area.code)}
          >
            <div className="zone-card-top">
              <span className="zone-name">
                <span className={`pulse-dot ${area.alertLevel}`} />
                {area.name}
              </span>
              <span className={`status-pill ${area.alertLevel}`} style={{ fontSize: 10, padding: '2px 7px' }}>
                {area.alertLevel}
              </span>
            </div>

            <div className="zone-metrics">
              <span>{area.remainingVolume.toLocaleString()} pkgs</span>
              <span>
                {area.actualStaff}/{area.requiredStaff} PH ({varianceLabel})
              </span>
            </div>

            {area.status === 'JAMMED' && (
              <div className="jam-banner">
                <AlertTriangle size={12} />
                JAMMED · {area.jammedMinutes}m stalled
              </div>
            )}
          </button>
        );
      })}
    </aside>
  );
}
