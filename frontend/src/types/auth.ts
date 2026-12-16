// Kiểu dữ liệu nhóm Auth theo openapi.yaml (RegisterRequest, LoginRequest, AuthTokens, UserSummary)

export type RoleName = "MEMBER" | "CHALLENGE_HOST" | "SYSTEM_ADMIN";

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
  /** Múi giờ IANA; bỏ trống thì server dùng Asia/Ho_Chi_Minh */
  timezoneIana?: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface UserSummary {
  id: number;
  email: string;
  role: RoleName;
  displayName: string;
}

export interface AuthTokens {
  accessToken: string;
  refreshToken: string;
  tokenType: "Bearer";
  /** Số giây access token còn hiệu lực */
  expiresIn: number;
  /** Số giây refresh token còn hiệu lực */
  refreshExpiresIn: number;
  user: UserSummary;
}
