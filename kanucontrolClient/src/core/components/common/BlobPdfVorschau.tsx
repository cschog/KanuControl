import { useEffect, useState } from "react";
import { Alert, Box, Button, Stack } from "@mui/material";

/** Own and release the authenticated PDF's object URL with the viewer. */
export default function BlobPdfVorschau({ pdf, dateiname }: { pdf: Blob; dateiname: string }) {
  const [preview, setPreview] = useState<{ pdf: Blob; url: string } | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const url = URL.createObjectURL(new Blob([pdf], { type: "application/pdf" }));
    setPreview({ pdf, url }); setFailed(false);
    return () => URL.revokeObjectURL(url);
  }, [pdf]);
  const url = preview?.pdf === pdf ? preview.url : null;
  if (!url) return null;
  return <Stack spacing={1}>
    <Stack direction="row" spacing={1} useFlexGap flexWrap="wrap">
      <Button component="a" href={url} target="_blank" rel="noopener noreferrer">PDF separat öffnen</Button>
      <Button component="a" href={url} download={dateiname}>PDF herunterladen</Button>
    </Stack>
    {failed && <Alert severity="info">Die Vorschau ist in diesem Browser nicht verfügbar. Bitte die PDF separat öffnen oder herunterladen.</Alert>}
    <Box component="iframe" title={`Programm-PDF: ${dateiname}`} src={url} onError={() => setFailed(true)} sx={{ width: "100%", height: { xs: 420, sm: 650 }, border: 1, borderColor: "divider" }} />
  </Stack>;
}
