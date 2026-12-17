import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "Điều khoản sử dụng",
};

// Bản nháp ngắn cho đồ án. Cần rà soát lại nội dung trước khi phát hành thật.
export default function TermsPage() {
  return (
    <>
      <h1>Điều khoản sử dụng</h1>
      <p className="text-sm text-slate-500">Cập nhật: 17/12/2026</p>
      <p>
        Khi tạo tài khoản và sử dụng HabitArena, bạn đồng ý với các điều khoản dưới đây. Nếu không
        đồng ý, vui lòng không sử dụng dịch vụ.
      </p>
      <h2>1. Tài khoản</h2>
      <ul>
        <li>Bạn chịu trách nhiệm giữ bí mật mật khẩu và mọi hoạt động trên tài khoản của mình.</li>
        <li>Thông tin đăng ký (tên hiển thị, email) cần chính xác và không mạo danh người khác.</li>
      </ul>
      <h2>2. Thử thách và bảng xếp hạng</h2>
      <ul>
        <li>Điểm XP, chuỗi ngày và thứ hạng được tính tự động theo dữ liệu bạn ghi nhận.</li>
        <li>Không gian lận (ghi nhận khống, dùng công cụ tự động) để tăng hạng. Tài khoản vi phạm có thể bị khoá.</li>
      </ul>
      <h2>3. Nội dung và hành vi</h2>
      <p>Không đăng nội dung xúc phạm, vi phạm pháp luật hoặc quấy rối người dùng khác trong thử thách nhóm.</p>
      <h2>4. Thay đổi điều khoản</h2>
      <p>Chúng tôi có thể cập nhật điều khoản này và sẽ thông báo trong ứng dụng khi có thay đổi quan trọng.</p>
    </>
  );
}
