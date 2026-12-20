import { request } from './http';

export interface WebAppConfig {
  captchaSiteKey: string;
}

let configLoading: Promise<WebAppConfig> | undefined;

export function webAppConfig(): Promise<WebAppConfig> {
  configLoading ??= request<WebAppConfig>('/bff/config');
  return configLoading;
}
