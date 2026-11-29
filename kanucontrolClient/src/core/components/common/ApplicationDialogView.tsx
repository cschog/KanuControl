import { useState } from "react";
import { Button, TextField, Typography } from "@mui/material";
import BaseDialog from "./BaseDialog";
import type { DialogRequest, DialogResult } from "./applicationDialogs";

export default function ApplicationDialogView({ request, onFinish }: { request: DialogRequest; onFinish: (request: DialogRequest, result: DialogResult) => void }) {
  const [value, setValue] = useState(request.defaultValue ?? "");
  const cancel = () => onFinish(request, request.kind === "prompt" ? null : false);
  const accept = () => onFinish(request, request.kind === "prompt" ? value : true);
  return <BaseDialog open title={request.title ?? (request.kind === "alert" ? "Hinweis" : request.kind === "prompt" ? "Eingabe" : "Aktion bestätigen")}
    onClose={cancel} maxWidth="sm" actions={<>
      {request.kind !== "alert" && <Button onClick={cancel}>Abbrechen</Button>}
      <Button variant="contained" color={request.destructive ? "error" : "primary"}
        onClick={accept} disabled={request.kind === "prompt" && !value.trim()}>
        {request.confirmLabel ?? (request.kind === "alert" ? "OK" : request.kind === "prompt" ? "Übernehmen" : "Bestätigen")}
      </Button>
    </>}>
    <Typography sx={{ whiteSpace: "pre-line" }}>{request.message}</Typography>
    {request.kind === "prompt" && <TextField autoFocus fullWidth label="Name" value={value} onFocus={event => event.target.select()}
      onChange={event => setValue(event.target.value)} onKeyDown={event => {
        if (event.key === "Enter" && !event.nativeEvent.isComposing && value.trim()) { event.preventDefault(); accept(); }
      }} />}
  </BaseDialog>;
}
