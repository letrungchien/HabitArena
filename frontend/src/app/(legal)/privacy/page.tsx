import type { Metadata } from "next";

export const metadata: Metadata = {
  title: "Chính sách bảo mật",
};

// Bản nháp ngắn cho đồ án. Cần rà soát lại nội dung trước khi phát hành thật.
export default function PrivacyPage() {
  return (
    <>
      <h1>Chính sách bảo mật</h1>
      <p className="text-sm text-slate-500">Cập nhật: 17/12/2026</p>
      <h2>1. Dữ liệu chúng tôi lưu</h2>
      <ul>
        <li>Thông tin tài khoản: tên hiển thị, email, múi giờ, ảnh đại diện (nếu có).</li>
        <li>Dữ liệu thói quen: thói quen bạn tạo, lần ghi nhận, phiên tập trung, điểm XP.</li>
        <li>Mật khẩu được mã hoá một chiều, không ai đọc được mật khẩu gốc.</li>
      </ul>
      <h2>2. Ai xem được dữ liệu của bạn</h2>
      <p>
        Tên hiển thị, điểm và thứ hạng hiện với thành viên cùng thử thách theo mức riêng tư bạn chọn
        trong Hồ sơ. Email không hiển thị cho người dùng khác.
      </p>
      <h2>3. Quyền của bạn</h2>
      <ul>
        <li>Xem và sửa thông tin hồ sơ bất cứ lúc nào.</li>
        <li>Yêu cầu xoá tài khoản bằng cách liên hệ quản trị viên.</li>
      </ul>
    </>
  );
}
