// Kiểu dữ liệu chung theo API contract (T006 / openapi.yaml)

export interface ApiMeta {
  timestampUtc?: string;
  correlationId?: string;
  [key: string]: unknown;
}

export interface SuccessEnvelope<T> {
  success: true;
  data: T;
  meta?: ApiMeta;
}

export interface ErrorDetail {
  field?: string;
  message: string;
}

export interface ErrorResponse {
  success: false;
  error: {
    code: string;
    message: string;
    details?: ErrorDetail[];
  };
  meta?: ApiMeta;
}
