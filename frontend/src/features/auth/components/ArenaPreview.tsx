/**
 * Bảng xếp hạng mini (chỉ để trang trí) ở panel giới thiệu.
 * Hoạt ảnh lặp 8 giây: "Bạn" nhận +50 XP rồi vượt lên hạng 1.
 * Chỉ dùng CSS (transform/opacity), tự dừng khi người dùng bật "giảm chuyển động".
 */
export function ArenaPreview() {
  return (
    <div aria-hidden="true" className="relative w-full max-w-[440px]">
      {/* Huy hiệu bay lơ lửng quanh thẻ */}
      <div className="absolute -top-5 -right-4 z-20 motion-safe:animate-float">
        <span className="flex items-center gap-2 rounded-full border border-orange-300/40 bg-orange-500/30 px-4 py-2 text-sm font-bold text-orange-50 shadow-lg shadow-orange-900/20 backdrop-blur-md">
          <span className="inline-block motion-safe:animate-flicker">🔥</span>
          streak 30 ngày
        </span>
      </div>
      <div
        className="absolute -bottom-5 left-8 z-20 motion-safe:animate-float"
        style={{ animationDelay: "-3s" }}
      >
        <span className="flex items-center gap-2 rounded-full border border-white/25 bg-white/15 px-4 py-2 text-sm font-bold text-white shadow-lg shadow-indigo-950/20 backdrop-blur-md">
          🏆 Hạng #1 tuần này
        </span>
      </div>

      <div className="relative overflow-hidden rounded-[20px] border border-white/20 bg-white/10 p-5 pb-8 shadow-2xl shadow-indigo-950/30 backdrop-blur-md">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-indigo-200">Thử thách nhóm</p>
            <p className="mt-0.5 font-bold text-white">Đọc sách 30 ngày</p>
          </div>
          <span className="flex items-center gap-1.5 rounded-full bg-emerald-400/15 px-2.5 py-1 text-xs font-semibold text-emerald-300">
            <span className="relative flex size-2">
              <span className="absolute inline-flex size-full rounded-full bg-emerald-400 opacity-75 motion-safe:animate-ping" />
              <span className="relative inline-flex size-2 rounded-full bg-emerald-400" />
            </span>
            Trực tiếp
          </span>
        </div>

        <div className="mt-4 flex gap-3">
          {/* Cột thứ hạng đứng yên, các dòng người chơi đổi chỗ */}
          <div className="flex flex-col">
            {["1", "2", "3"].map((rank, i) => (
              <span
                key={rank}
                className={`flex h-14 w-6 items-center justify-center text-sm font-extrabold ${
                  i === 0 ? "text-amber-300" : "text-indigo-200/80"
                }`}
              >
                {rank}
              </span>
            ))}
          </div>

          <div className="flex flex-1 flex-col">
            <ArenaRow
              initials="LA"
              name="Lan Anh"
              avatar="bg-pink-400/90"
              bar="w-[92%]"
              xp={<span>2.480</span>}
              className="motion-safe:animate-rank-down"
            />
            <ArenaRow
              highlight
              initials="B"
              name="Bạn"
              avatar="bg-orange-400"
              bar="w-[90%]"
              barDelay="0.15s"
              xp={
                <span className="relative inline-grid">
                  <span className="col-start-1 row-start-1 motion-safe:animate-xp-old">2.450</span>
                  <span className="col-start-1 row-start-1 opacity-0 motion-safe:animate-xp-new">2.500</span>
                  <span className="absolute -top-4 right-0 whitespace-nowrap text-xs font-extrabold text-emerald-300 opacity-0 motion-safe:animate-xp-pop">
                    +50 XP
                  </span>
                </span>
              }
              className="relative z-10 motion-safe:animate-rank-up"
            />
            <ArenaRow
              initials="MQ"
              name="Minh Quân"
              avatar="bg-sky-400/90"
              bar="w-[78%]"
              barDelay="0.3s"
              xp={<span>2.210</span>}
            />
          </div>
        </div>

        {/* 7 ngày gần nhất: các chấm sáng lần lượt */}
        <div className="mt-4 flex items-center justify-between border-t border-white/10 pt-4">
          <span className="text-xs font-medium text-indigo-200">7 ngày gần nhất</span>
          <div className="flex gap-1.5">
            {Array.from({ length: 7 }, (_, i) => (
              <span
                key={i}
                className="size-5 rounded-md bg-gradient-to-br from-orange-300 to-orange-500 shadow-sm shadow-orange-900/30 motion-safe:animate-dot-fill"
                style={{ animationDelay: `${0.6 + i * 0.12}s` }}
              />
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

function ArenaRow({
  initials,
  name,
  avatar,
  bar,
  barDelay = "0s",
  xp,
  highlight = false,
  className = "",
}: {
  initials: string;
  name: string;
  avatar: string;
  bar: string;
  barDelay?: string;
  xp: React.ReactNode;
  highlight?: boolean;
  className?: string;
}) {
  return (
    <div className={`h-14 py-1 ${className}`}>
      <div
        className={`flex h-full items-center gap-3 rounded-[12px] px-3 ${
          highlight ? "bg-white/20 ring-1 ring-white/30" : ""
        }`}
      >
        <span
          className={`flex size-8 shrink-0 items-center justify-center rounded-full text-xs font-bold text-white ${avatar}`}
        >
          {initials}
        </span>
        <div className="min-w-0 flex-1">
          <p className="truncate text-sm font-semibold text-white">{name}</p>
          <div className="mt-1 h-1.5 overflow-hidden rounded-full bg-white/10">
            <div
              className={`h-full origin-left rounded-full ${
                highlight ? "bg-gradient-to-r from-amber-300 to-orange-400" : "bg-white/50"
              } ${bar} motion-safe:animate-grow-x`}
              style={{ animationDelay: barDelay }}
            />
          </div>
        </div>
        <span className="w-14 text-right text-sm font-bold tabular-nums text-white">{xp}</span>
      </div>
    </div>
  );
}
