"use client";

import { useTheme } from "next-themes";
import { Toaster as Sonner, type ToasterProps } from "sonner";
import {
  CircleCheck,
  Info,
  Loader2,
  OctagonX,
  TriangleAlert,
} from "lucide-react";

export function Toaster({ ...props }: ToasterProps) {
  const { resolvedTheme = "dark" } = useTheme();

  return (
    <Sonner
      theme={resolvedTheme === "light" ? "light" : "dark"}
      position="bottom-right"
      richColors
      closeButton
      className="toaster group"
      icons={{
        success: <CircleCheck size={16} />,
        info: <Info size={16} />,
        warning: <TriangleAlert size={16} />,
        error: <OctagonX size={16} />,
        loading: <Loader2 size={16} className="spin" />,
      }}
      toastOptions={{
        classNames: {
          toast: "paylink-toast",
          title: "paylink-toast-title",
          description: "paylink-toast-desc",
          actionButton: "paylink-toast-action",
          cancelButton: "paylink-toast-cancel",
        },
      }}
      {...props}
    />
  );
}
