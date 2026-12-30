"use client";

/** Mã mời, chỉ chủ thử thách thấy (US-07.5). */
export function InviteCodeCard({
  code,
  onRegenerate,
  onCopied,
}: {
  code: string;
  onRegenerate: () => void;
  onCopied: (ok: boolean) => void;
}) {
  async function copy() {
    try {
      await navigator.clipboard.writeText(code);
      onCopied(true);
    } catch {
      // Trình duyệt chặn hoặc trang không chạy HTTPS
      onCopied(false);
    }
  }

  return (
    <section
      aria-labelledby="challenge-code-title"
      className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm"
    >
      <h3 id="challenge-code-title" className="font-bold text-slate-900">
        Mã mời
      </h3>
      <p className="mt-3 rounded-[12px] bg-primary-50 px-4 py-3 text-center font-mono text-xl font-bold tracking-wider text-primary-700 select-all">
        {code}
      </p>
      <p className="mt-2 text-sm text-slate-600">Gửi mã này cho bạn bè để họ tham gia.</p>
      <div className="mt-4 flex flex-wrap gap-2">
        <button
          type="button"
          onClick={copy}
          className="flex-1 rounded-[10px] bg-primary-600 px-4 py-2.5 text-sm font-semibold whitespace-nowrap text-white hover:bg-primary-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
        >
          Sao chép
        </button>
        <button
          type="button"
          onClick={onRegenerate}
          className="flex-1 rounded-[10px] bg-slate-100 px-4 py-2.5 text-sm font-semibold whitespace-nowrap text-slate-700 hover:bg-slate-200 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
        >
          Đổi mã
        </button>
      </div>
    </section>
  );
}
