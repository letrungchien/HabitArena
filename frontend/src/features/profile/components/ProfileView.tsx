"use client";

import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { Toast, useToast } from "@/components/ui/Toast";
import { useAuth } from "@/features/auth/AuthProvider";
import { ApiError, toApiError } from "@/lib/api";
import { updateStoredUser } from "@/lib/token-storage";
import { getMyProfile, toUpdateRequest, updateMyProfile } from "@/services/profile.service";
import type { Profile, UpdateProfileRequest } from "@/types/profile";
import { PrivacyCard } from "@/features/profile/components/PrivacyCard";
import { ProfileInfoCard } from "@/features/profile/components/ProfileInfoCard";
import { ReminderCard } from "@/features/profile/components/ReminderCard";
import { TimezoneCard } from "@/features/profile/components/TimezoneCard";

/**
 * Màn hình Hồ sơ cá nhân (T025): xem và sửa tên, ảnh, múi giờ IANA, nhắc nhở, quyền riêng tư.
 * API PUT /profile/me ghi đè toàn bộ nên mỗi lần lưu đều gửi đủ các trường, chỉ thay phần vừa đổi.
 */
export function ProfileView() {
  const router = useRouter();
  const { signOut } = useAuth();
  const [profile, setProfile] = useState<Profile | null>(null);
  const [loadError, setLoadError] = useState<ApiError | null>(null);
  const [signingOut, setSigningOut] = useState(false);
  const { toast, show, dismiss } = useToast();

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      setProfile(await getMyProfile());
    } catch (err) {
      setLoadError(toApiError(err));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const save = useCallback(
    async (changes: Partial<UpdateProfileRequest>, successText: string): Promise<ApiError | null> => {
      if (!profile) return null;
      try {
        const updated = await updateMyProfile(toUpdateRequest(profile, changes));
        setProfile(updated);
        if (updated.displayName !== profile.displayName) {
          updateStoredUser({ displayName: updated.displayName });
        }
        show("success", successText);
        return null;
      } catch (err) {
        const apiError = toApiError(err);
        show("error", apiError.details[0]?.message ?? apiError.message);
        return apiError;
      }
    },
    [profile, show],
  );

  async function handleSignOut() {
    setSigningOut(true);
    await signOut();
    router.replace("/login");
  }

  if (loadError) {
    return (
      <section className="rounded-[var(--radius-card)] border border-red-200 bg-white p-8 text-center">
        <p className="text-lg font-semibold text-slate-900">Không tải được hồ sơ</p>
        <p className="mt-2 text-slate-600">{loadError.message}</p>
        <button
          type="button"
          onClick={load}
          className="mt-5 rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700"
        >
          Thử lại
        </button>
      </section>
    );
  }

  if (!profile) return <ProfileSkeleton />;

  return (
    <div className="space-y-6">
      <ProfileInfoCard profile={profile} onSave={save} />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="min-w-0 lg:col-span-2">
          <TimezoneCard profile={profile} onSave={save} />
        </div>
        <div className="min-w-0 space-y-6">
          <ReminderCard profile={profile} onSave={save} />
          <PrivacyCard profile={profile} onSave={save} />
          <button
            type="button"
            onClick={handleSignOut}
            disabled={signingOut}
            className="flex w-full items-center justify-center gap-2 rounded-[12px] bg-red-50 px-5 py-3.5 font-semibold text-red-700 hover:bg-red-100 disabled:opacity-60"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="size-5" aria-hidden="true">
              <path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 8l-4 4 4 4M6 12h10" strokeLinecap="round" strokeLinejoin="round" />
            </svg>
            {signingOut ? "Đang đăng xuất..." : "Đăng xuất"}
          </button>
        </div>
      </div>

      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

function ProfileSkeleton() {
  return (
    <div className="space-y-6" aria-busy="true" aria-label="Đang tải hồ sơ">
      <div className="flex animate-pulse items-center gap-5 rounded-[var(--radius-card)] border border-slate-200 bg-white p-8">
        <div className="size-24 rounded-[16px] bg-slate-200" />
        <div className="flex-1 space-y-3">
          <div className="h-7 w-1/3 rounded bg-slate-200" />
          <div className="h-4 w-1/4 rounded bg-slate-200" />
        </div>
      </div>
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="h-96 animate-pulse rounded-[var(--radius-card)] bg-white lg:col-span-2" />
        <div className="h-96 animate-pulse rounded-[var(--radius-card)] bg-white" />
      </div>
    </div>
  );
}
