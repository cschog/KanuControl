import { createRoot, type Root } from "react-dom/client";
import { ThemeProvider } from "@mui/material";
import ApplicationDialogView from "./ApplicationDialogView";
import theme from "@/core/theme/theme";

interface DialogOptions {
  title?: string;
  confirmLabel?: string;
  destructive?: boolean;
}
export type DialogResult = boolean | string | null;
export interface DialogRequest extends DialogOptions {
  kind: "confirm" | "prompt" | "alert";
  message: string;
  defaultValue?: string;
  resolve: (result: DialogResult) => void;
}
const queue: DialogRequest[] = [];
let root: Root | undefined;
let sequence = 0;

function renderNext() {
  if (!root) {
    const container = document.createElement("div");
    container.dataset.applicationDialogs = "true";
    document.body.appendChild(container);
    root = createRoot(container);
  }
  const request = queue[0];
  root.render(request ? <ThemeProvider theme={theme}><ApplicationDialogView key={++sequence} request={request} onFinish={finish} /></ThemeProvider> : null);
}
function finish(request: DialogRequest, result: DialogResult) {
  if (queue[0] !== request) return;
  queue.shift();
  renderNext();
  request.resolve(result);
}
function enqueue(request: Omit<DialogRequest, "resolve">) {
  return new Promise<DialogResult>(resolve => {
    queue.push({ ...request, resolve });
    if (queue.length === 1) renderNext();
  });
}
export async function confirmDialog(message: string, options: DialogOptions = {}): Promise<boolean> {
  return (await enqueue({ ...options, message, kind: "confirm" })) === true;
}
export async function promptDialog(message: string, defaultValue = "", options: DialogOptions = {}): Promise<string | null> {
  const result = await enqueue({ ...options, message, defaultValue, kind: "prompt" });
  return typeof result === "string" ? result : null;
}
export async function alertDialog(message: string, options: DialogOptions = {}): Promise<void> {
  await enqueue({ ...options, message, kind: "alert" });
}
