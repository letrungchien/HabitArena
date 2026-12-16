import { Logo } from "@/components/brand/Logo";

/** Panel giới thiệu bên trái màn hình Đăng nhập / Đăng ký (chỉ hiện từ lg trở lên). */
export function AuthHero() {
  return (
    <section className="relative hidden overflow-hidden bg-gradient-to-br from-[#5B54E8] via-[#3525D6] to-[#5B33A8] lg:flex lg:w-1/2 lg:items-center">
      {/* Hoạ tiết trang trí */}
      <div
        aria-hidden="true"
        className="absolute right-[8%] top-[24%] size-48 rotate-12 rounded-[36px] border border-white/15"
      />
      <div
        aria-hidden="true"
        className="absolute bottom-[22%] left-[4%] size-32 rounded-full border border-white/10"
      />
      <div
        aria-hidden="true"
        className="absolute -bottom-32 -right-24 size-96 rounded-full bg-fuchsia-500/20 blur-3xl"
      />

      <div className="relative z-10 max-w-xl px-12 xl:px-20">
        <Logo tone="light" />
        <h1 className="mt-8 text-5xl font-extrabold leading-[1.08] tracking-tight text-white xl:text-6xl">
          Xây thói quen tốt, cùng nhau thi đua mỗi ngày
        </h1>
        <p className="mt-6 text-lg leading-relaxed text-indigo-100/90">
          Biến mục tiêu cá nhân thành hành trình chinh phục đầy hứng khởi. Duy
          trì chuỗi ngày liên tiếp, thăng hạng cùng bạn bè và nhận thưởng XP mỗi
          ngày.
        </p>

        <ul className="mt-10 flex flex-wrap gap-3 text-base font-semibold">
          <li className="rounded-full border border-orange-300/40 bg-orange-500/25 px-5 py-2.5 text-orange-100">
            🔥 streak 30 ngày
          </li>
          <li className="rounded-full border border-white/20 bg-white/10 px-5 py-2.5 text-white">
            🏆 Hạng #1
          </li>
          <li className="rounded-full border border-white/20 bg-white/10 px-5 py-2.5 text-emerald-300">
            ✨ +50 XP
          </li>
        </ul>
      </div>
    </section>
  );
}
