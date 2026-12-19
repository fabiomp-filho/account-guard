import type { ThemeConfig } from 'antd';

export const palette = {
  ink: '#1F2A37',
  inkSecondary: '#4B5565',
  paper: '#F7F8FA',
  surface: '#FFFFFF',
  line: '#E4E7EC',
  slate: '#2F5D8A',
  riskHigh: '#B42318',
  riskMedium: '#B54708',
  riskLow: '#3F7D4E',
} as const;

export const theme: ThemeConfig = {
  token: {
    fontFamily: "'IBM Plex Sans', system-ui, sans-serif",
    fontSize: 15,
    colorPrimary: palette.slate,
    colorLink: palette.slate,
    colorText: palette.ink,
    colorTextSecondary: palette.inkSecondary,
    colorBgLayout: palette.paper,
    colorBorder: palette.line,
    colorBorderSecondary: palette.line,
    colorError: palette.riskHigh,
    colorWarning: palette.riskMedium,
    colorSuccess: palette.riskLow,
    borderRadius: 4,
    boxShadow: 'none',
    boxShadowSecondary: 'none',
  },
  components: {
    Button: { primaryShadow: 'none', defaultShadow: 'none' },
    Table: { headerBg: palette.paper, headerColor: palette.inkSecondary, headerSplitColor: 'transparent' },
    Layout: { headerBg: palette.surface, headerHeight: 56 },
  },
};
