import { Tag } from 'antd';
import type { RiskLevel } from '../api/account';
import { palette } from '../theme';

const RISK_STYLE: Record<RiskLevel, { label: string; color: string }> = {
  LOW: { label: 'Low', color: palette.riskLow },
  MEDIUM: { label: 'Medium', color: palette.riskMedium },
  HIGH: { label: 'High', color: palette.riskHigh },
};

export function RiskTag({ level }: { level: RiskLevel }) {
  const { label, color } = RISK_STYLE[level];
  return (
    <Tag variant="outlined" style={{ color, borderColor: color, background: 'transparent', marginInlineEnd: 0 }}>
      {label}
    </Tag>
  );
}
