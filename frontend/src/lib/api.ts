import axios, {
  AxiosError,
  type AxiosRequestConfig,
  type InternalAxiosRequestConfig,
} from "axios";
import type { ErrorDetail, ErrorResponse, SuccessEnvelope } from "@/types/api";
import type { AuthTokens } from "@/types/auth";
import {
  clearTokens,
  getAccessToken,
  getRefreshToken,
  isRemembered,
  markSessionExpired,
  saveTokens,
} from "@/lib/token-storage";
import { loginUrl } from "@/features/auth/lib/redirect";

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

/** Các endpoint không cần (và không được) gắn JWT hay tự refresh khi gặp 401. */
const PUBLIC_AUTH_PATHS = ["/auth/login", "/auth/register", "/auth/refresh"];

function isPublicAuthRequest(url?: string): boolean {
  return !!url && PUBLIC_AUTH_PATHS.some((p) => url.endsWith(p));
}

api.interceptors.request.use((config) => {
  if (typeof crypto !== "undefined" && "randomUUID" in crypto) {
    config.headers.set("X-Correlation-Id", crypto.randomUUID());
  }
  // Tự gắn access token cho mọi request cần đăng nhập
  const accessToken = getAccessToken();
  if (accessToken && !isPublicAuthRequest(config.url)) {
    config.headers.set("Authorization", `Bearer ${accessToken}`);
  }
  return config;
});

/**
 * Client "trần" (không interceptor) chỉ dùng để gọi /auth/refresh,
 * tránh vòng lặp 401 → refresh → 401...
 */
const refreshClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  headers: { "Content-Type": "application/json" },
});

/**
 * Chỉ chạy một lần refresh tại một thời điểm. Nếu nhiều request cùng nhận 401,
 * tất cả chờ chung một promise rồi gửi lại với token mới (single-flight).
 */
let refreshPromise: Promise<string> | null = null;

async function refreshAccessToken(): Promise<string> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) throw new Error("NO_REFRESH_TOKEN");

  const res = await refreshClient.post<SuccessEnvelope<AuthTokens>>(
    "/auth/refresh",
    { refreshToken },
  );
  const tokens = res.data.data;
  // Refresh token xoay vòng: lưu cả cặp mới, giữ nguyên lựa chọn "ghi nhớ"
  saveTokens(tokens, isRemembered());
  return tokens.accessToken;
}

/** Xin access token mới, dùng chung cho REST và WebSocket. */
export function renewAccessToken(): Promise<string> {
  refreshPromise ??= refreshAccessToken().finally(() => {
    refreshPromise = null;
  });
  return refreshPromise;
}

/** Hết phiên đăng nhập: xoá token và chuyển về /login, nhớ trang đang đứng để quay lại sau. */
function handleSessionExpired(): void {
  if (typeof window !== "undefined") markSessionExpired();
  clearTokens();
  if (typeof window === "undefined") return;
  const { pathname, search } = window.location;
  if (pathname.startsWith("/login")) return;
  window.location.assign(loginUrl(pathname + search, "session_expired"));
}

type RetriableConfig = InternalAxiosRequestConfig & { _retry?: boolean };

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const original = error.config as RetriableConfig | undefined;
    const status = error.response?.status;

    const canRefresh =
      status === 401 &&
      original !== undefined &&
      !original._retry &&
      !isPublicAuthRequest(original.url) &&
      getRefreshToken() !== null;

    if (!canRefresh) {
      if (status === 401 && original && !isPublicAuthRequest(original.url)) {
        handleSessionExpired();
      }
      return Promise.reject(error);
    }

    original._retry = true;
    try {
      const newAccessToken = await renewAccessToken();
      original.headers.set("Authorization", `Bearer ${newAccessToken}`);
      return api(original as AxiosRequestConfig);
    } catch (refreshError) {
      handleSessionExpired();
      return Promise.reject(refreshError);
    }
  },
);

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
