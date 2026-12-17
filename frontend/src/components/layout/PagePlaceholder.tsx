/** Khung tạm cho các màn hình chưa làm: tiêu đề và mô tả nội dung sẽ có. */
export function PagePlaceholder({ title, description }: { title: string; description: string }) {
  return (
    <section className="rounded-[var(--radius-card)] border border-dashed border-slate-300 bg-white p-6 sm:p-8">
      <h2 className="text-xl font-bold text-slate-900">{title}</h2>
      <p className="mt-2 max-w-2xl text-slate-600">{description}</p>
      <p className="mt-4 inline-flex rounded-full bg-primary-50 px-3 py-1 text-sm font-medium text-primary-700">
        Màn hình đang được xây dựng
      </p>
    </section>
  );
}
