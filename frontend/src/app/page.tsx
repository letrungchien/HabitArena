import { redirect } from "next/navigation";

/** Trang gốc chuyển thẳng vào màn hình Hôm nay. */
export default function HomePage() {
  redirect("/today");
}
