import { Logo } from "@/components/brand/Logo";
import { ArenaPreview } from "@/features/auth/components/ArenaPreview";

const HERO_GRADIENT =
  "bg-[linear-gradient(135deg,#5B54E8_0%,#3525D6_40%,#5B33A8_75%,#7C3AED_100%)] bg-[length:200%_200%]";

/** Vòng tròn đồng tâm kiểu "đấu trường", xoay rất chậm. */
function ArenaRings({ className = "" }: { className?: string }) {
  return (
    <div aria-hidden="true" className={`pointer-events-none absolute ${className}`}>
      <div className="relative size-full motion-safe:animate-spin-slow">
        <div className="absolute inset-0 rounded-full border border-white/10" />
        <div className="absolute inset-[12%] rounded-full border border-dashed border-white/15" />
        <div className="absolute inset-[26%] rounded-full border border-white/10" />
        <span className="absolute left-1/2 top-0 size-2 -translate-x-1/2 -translate-y-1/2 rounded-full bg-orange-300/70" />
        <span className="absolute bottom-[12%] left-[12%] size-1.5 rounded-full bg-emerald-300/70" />
      </div>
    </div>
  );
}

/** Panel giới thiệu bên trái màn Đăng nhập / Đăng ký (từ lg trở lên). */
export function AuthHero() {
  return (
    <section
      className={`relative hidden overflow-hidden lg:sticky lg:top-0 lg:flex lg:h-dvh lg:w-1/2 lg:items-center ${HERO_GRADIENT} motion-safe:animate-gradient-pan`}
    >
      {/* Đốm sáng trôi chậm */}
      <div
        aria-hidden="true"
        className="absolute -left-24 top-[8%] size-80 rounded-full bg-sky-400/25 blur-3xl motion-safe:animate-drift"
      />
      <div
        aria-hidden="true"
        className="absolute -bottom-32 -right-24 size-[28rem] rounded-full bg-fuchsia-500/30 blur-3xl motion-safe:animate-drift"
        style={{ animationDelay: "-9s" }}
      />
      <div
        aria-hidden="true"
        className="absolute right-[18%] top-[6%] size-40 rounded-full bg-orange-400/20 blur-3xl motion-safe:animate-drift"
        style={{ animationDelay: "-4s" }}
      />
      <ArenaRings className="-right-40 top-[10%] size-[34rem]" />
      {/* Lưới chấm mờ */}
      <div
        aria-hidden="true"
        className="absolute inset-0 bg-[radial-gradient(rgba(255,255,255,0.12)_1px,transparent_1px)] [background-size:24px_24px] [mask-image:linear-gradient(to_bottom,black,transparent_85%)]"
      />

      <div className="relative z-10 w-full max-w-[640px] px-12 py-12 xl:px-20">
        <div className="motion-safe:animate-fade-up">
          <Logo tone="light" />
        </div>
        <p
          className="mt-8 text-[44px] font-extrabold leading-[1.08] tracking-tight text-white motion-safe:animate-fade-up xl:text-[54px]"
          style={{ animationDelay: "0.08s" }}
        >
          <span className="block">Xây thói quen tốt,</span>
          <span className="block">
            cùng nhau{" "}
            <span className="bg-[linear-gradient(90deg,#FDBA74,#FDE68A,#FB923C,#FDBA74)] bg-[length:200%_auto] bg-clip-text whitespace-nowrap text-transparent motion-safe:animate-text-shine">
              thi đua
            </span>
          </span>
          <span className="block">mỗi ngày</span>
        </p>
        <p
          className="mt-5 max-w-[30rem] text-lg leading-relaxed text-indigo-100/90 motion-safe:animate-fade-up"
          style={{ animationDelay: "0.16s" }}
        >
          Biến mục tiêu cá nhân thành hành trình chinh phục. Giữ chuỗi ngày liên tiếp, thăng hạng
          cùng bạn bè và nhận thưởng XP mỗi ngày.
        </p>
        <div className="mt-10 motion-safe:animate-fade-up" style={{ animationDelay: "0.24s" }}>
          <ArenaPreview />
        </div>
      </div>
    </section>
  );
}

/** Dải giới thiệu gọn cho điện thoại/máy tính bảng (dưới lg). Nhẹ: không blur động. */
export function AuthMobileHero() {
  return (
    <section
      className={`relative overflow-hidden px-6 pb-20 pt-8 text-white lg:hidden ${HERO_GRADIENT} motion-safe:animate-gradient-pan`}
    >
      <ArenaRings className="-right-24 -top-24 size-72" />
      <div className="relative mx-auto flex max-w-[460px] flex-col items-center text-center">
        <Logo tone="light" />
        <p className="mt-4 text-[22px] font-extrabold leading-tight tracking-tight sm:text-2xl">
          Xây thói quen tốt, cùng nhau{" "}
          <span className="bg-[linear-gradient(90deg,#FDBA74,#FDE68A,#FB923C,#FDBA74)] bg-[length:200%_auto] bg-clip-text whitespace-nowrap text-transparent motion-safe:animate-text-shine">
            thi đua
          </span>{" "}
          mỗi ngày
        </p>
        <ul aria-hidden="true" className="mt-4 flex flex-wrap justify-center gap-2 text-xs font-bold">
          <li className="flex items-center gap-1 rounded-full border border-orange-300/40 bg-orange-500/25 px-3 py-1.5 text-orange-50 motion-safe:animate-float">
            <span className="inline-block motion-safe:animate-flicker">🔥</span> streak 30 ngày
          </li>
          <li
            className="rounded-full border border-white/20 bg-white/10 px-3 py-1.5 motion-safe:animate-float"
            style={{ animationDelay: "-2s" }}
          >
            🏆 Hạng #1
          </li>
          <li
            className="rounded-full border border-white/20 bg-white/10 px-3 py-1.5 text-emerald-300 motion-safe:animate-float"
            style={{ animationDelay: "-4s" }}
          >
            ✨ +50 XP
          </li>
        </ul>
      </div>
    </section>
  );
}
