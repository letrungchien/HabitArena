import axios, { AxiosError } from "axios";
import type { ErrorDetail, ErrorResponse } from "@/types/api";

/**
 * API client dùng chung. Mọi request đi qua API Gateway với tiền tố /api/v1.
 * Cấu hình qua biến môi trường NEXT_PUBLIC_API_BASE_URL (xem .env.example).
 */
export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080/api/v1";

export const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  headers: { "Content-Type": "application/json" },
});

api.interceptors.request.use((config) => {
  if (typeof crypto !== "undefined" && "randomUUID" in crypto) {
    config.headers.set("X-Correlation-Id", crypto.randomUUID());
  }
  return config;
});

/** Lỗi đã chuẩn hoá để UI hiển thị trực tiếp. */
export class ApiError extends Error {
  constructor(
    message: string,
    /** Mã lỗi theo contract (VALIDATION_ERROR, EMAIL_ALREADY_EXISTS...) hoặc mã nội bộ của client */
    public readonly code: string,
    public readonly status?: number,
    public readonly details: ErrorDetail[] = [],
  ) {
    super(message);
    this.name = "ApiError";
  }
}

function isErrorResponse(data: unknown): data is ErrorResponse {
  return (
    typeof data === "object" &&
    data !== null &&
    "error" in data &&
    typeof (data as ErrorResponse).error?.code === "string"
  );
}

/** Chuyển mọi lỗi (axios, mạng, timeout) thành ApiError với thông điệp tiếng Việt. */
export function toApiError(err: unknown): ApiError {
  if (err instanceof ApiError) return err;

  if (axios.isAxiosError(err)) {
    const axErr = err as AxiosError<unknown>;
    const res = axErr.response;

    if (!res) {
      if (axErr.code === "ECONNABORTED") {
        return new ApiError(
          "Máy chủ phản hồi quá lâu. Vui lòng thử lại sau ít phút.",
          "TIMEOUT",
        );
      }
      return new ApiError(
        "Không kết nối được tới máy chủ. Hãy kiểm tra mạng hoặc thử lại sau.",
        "NETWORK_ERROR",
      );
    }

    if (isErrorResponse(res.data)) {
      const { code, message, details } = res.data.error;
      return new ApiError(message, code, res.status, details ?? []);
    }

    if (res.status === 404 || res.status === 501 || res.status >= 502) {
      return new ApiError(
        "Dịch vụ hiện chưa sẵn sàng. Vui lòng thử lại sau.",
        "SERVICE_UNAVAILABLE",
        res.status,
      );
    }

    return new ApiError(
      "Đã có lỗi xảy ra. Vui lòng thử lại.",
      "UNKNOWN_ERROR",
      res.status,
    );
  }

  return new ApiError("Đã có lỗi xảy ra. Vui lòng thử lại.", "UNKNOWN_ERROR");
}
