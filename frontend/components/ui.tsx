"use client";
// Button, Input and dialog primitives follow the shadcn Radix composition.
import { Dialog } from "radix-ui";
import { cva } from "class-variance-authority";
import { cn as merge } from "./utils";
import { X } from "lucide-react";
import type { ComponentProps } from "react";
const button = cva("button", {
  variants: {
    variant: { primary: "primary", secondary: "secondary", ghost: "ghost" },
  },
  defaultVariants: { variant: "secondary" },
});
export function Button({
  className = "",
  variant = "secondary",
  ...props
}: ComponentProps<"button"> & { variant?: "primary" | "secondary" | "ghost" }) {
  return (
    <button {...props} className={merge(button({ variant }), className)} />
  );
}
export function Input({ className = "", ...props }: ComponentProps<"input">) {
  return <input {...props} className={"field " + className} />;
}
export function Label(props: ComponentProps<"label">) {
  return <label {...props} />;
}
export function Overlay({
  open,
  onOpenChange,
  title,
  description,
  children,
  sheet = false,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: string;
  description: string;
  children: React.ReactNode;
  sheet?: boolean;
}) {
  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Overlay className="shade" />
        <Dialog.Content className={sheet ? "sheet" : "dialog"}>
          <div className="dialog-head">
            <Dialog.Title>{title}</Dialog.Title>
            <Dialog.Close asChild>
              <Button variant="ghost" aria-label="Close">
                <X size={19} />
              </Button>
            </Dialog.Close>
          </div>
          <Dialog.Description className="muted">
            {description}
          </Dialog.Description>
          {children}
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
