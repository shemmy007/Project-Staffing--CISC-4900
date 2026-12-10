import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';

export interface ChartPoint {
  simMinute: number;
  remainingVolume: number;
}

interface VolumeChartProps {
  zoneName: string;
  data: ChartPoint[];
}

export function VolumeChart({ zoneName, data }: VolumeChartProps) {
  return (
    <div className="panel-card">
      <div className="panel-card-header">
        <h3 className="panel-card-title">Live Volume Burn — {zoneName}</h3>
        <span style={{ fontSize: 12, color: '#64748b' }}>
          {data.length} ticks recorded
        </span>
      </div>

      {data.length === 0 ? (
        <div className="empty-state">Waiting for telemetry points...</div>
      ) : (
        <div className="chart-wrap">
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={data} margin={{ top: 8, right: 12, left: 4, bottom: 0 }}>
              <defs>
                <linearGradient id="volumeFill" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#3b82f6" stopOpacity={0.4} />
                  <stop offset="95%" stopColor="#3b82f6" stopOpacity={0.02} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="3 3" stroke="#243047" />
              <XAxis
                dataKey="simMinute"
                stroke="#64748b"
                fontSize={11}
                tickFormatter={(m) => `${m}m`}
              />
              <YAxis
                stroke="#64748b"
                fontSize={11}
                tickFormatter={(v) => `${Math.round(Number(v) / 1000)}k`}
              />
              <Tooltip
                contentStyle={{
                  backgroundColor: '#0f172a',
                  border: '1px solid #334155',
                  borderRadius: 8,
                  color: '#f1f5f9',
                  fontSize: 12,
                }}
                labelFormatter={(m) => `Sim Minute ${m}`}
                formatter={(value) => [
                  `${Number(value ?? 0).toLocaleString()} pkgs`,
                  'Remaining',
                ]}
              />
              <Area
                type="monotone"
                dataKey="remainingVolume"
                stroke="#3b82f6"
                strokeWidth={2.2}
                fill="url(#volumeFill)"
                isAnimationActive={false}
              />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      )}
    </div>
  );
}
