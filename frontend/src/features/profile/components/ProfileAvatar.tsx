"use client";

import { useEffect, useState } from "react";
import { initialsOf } from "@/lib/initials";

/** Ảnh đại diện; không có ảnh hoặc ảnh lỗi thì hiện chữ cái đầu của tên. */
export function ProfileAvatar({
  name,
  url,
  className = "size-24 text-3xl",
}: {
  name: string;
  url: string | null;
  className?: string;
}) {
  const [broken, setBroken] = useState(false);
  useEffect(() => setBroken(false), [url]);

  if (url && !broken) {
    return (
      // Ảnh từ địa chỉ bất kỳ người dùng nhập nên không dùng next/image (cần khai báo domain trước)
      // eslint-disable-next-line @next/next/no-img-element
      <img
        src={url}
        alt={`Ảnh đại diện của ${name}`}
        onError={() => setBroken(true)}
        referrerPolicy="no-referrer"
        className={`${className} shrink-0 rounded-[16px] object-cover ring-4 ring-primary-50`}
      />
    );
  }
  return (
    <div
      aria-hidden="true"
      className={`${className} flex shrink-0 items-center justify-center rounded-[16px] bg-gradient-to-br from-primary-500 to-primary-700 font-bold text-white ring-4 ring-primary-50`}
    >
      {initialsOf(name)}
    </div>
  );
}
