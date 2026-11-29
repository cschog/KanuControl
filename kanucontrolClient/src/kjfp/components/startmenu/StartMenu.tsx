import { formatPersonName } from "@/core/utils/personName";
import { Box, Alert, Paper, Typography } from "@mui/material";
import Grid from "@mui/material/Grid";
import { useNavigate } from "react-router-dom";
import { useEffect, useState } from "react";
import { getAllVereine } from "@/core/api/services/vereinApi";
import { getPersonsPaged } from "@/core/api/services/personApi";

import { MenueHeader } from "@/core/components/layout/MenueHeader";
import { useAppContext } from "@/core/components/context/AppContext";
import { ModuleButton } from "@/core/components/common/ModuleButton";
import { moduleTypeMap } from "@/core/theme/moduleMap";
import { FeedbackFab } from "@/core/components/userFeedBack/featureBase/FeedbackFab";
import { ErrorDialog } from "@/core/components/common/ErrorDialog";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";

const StartMenue = () => {
  const { schema, active, loading } = useAppContext();
  const navigate = useNavigate();

  const [vereinCount, setVereinCount] = useState(0);
  const [personenCount, setPersonenCount] = useState(0);
  const [loadingStammdaten, setLoadingStammdaten] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const loadStammdaten = async () => {
      try {
        setLoadingStammdaten(true);

        const [vereine, personen] = await Promise.all([getAllVereine(), getPersonsPaged(0, 1)]);

        setVereinCount(vereine.length);
        setPersonenCount(personen.totalElements);
      } catch (err: unknown) {
        console.error("Fehler beim Laden der Stammdaten", err);
        setError(getApiErrorMessage(err));
      } finally {
        setLoadingStammdaten(false);
      }
    };

    loadStammdaten();
  }, []);

  const contextText = active
    ? `Mandant: ${schema} · ${active.name} · ${formatPersonName(active.leiter?.name, active.leiter?.vorname, "first")}`
    : `Mandant: ${schema}`;

  const allgemeineButtons = [
    {
      key: "vereine",
      label: "Vereine",
      path: "/vereine",
      disabled: false,
    },
    {
      key: "mitglieder",
      label: "Mitglieder",
      path: "/personen",
      disabled: vereinCount === 0,
    },
    {
      key: "veranstaltungen",
      label: "Veranstaltungen",
      path: "/veranstaltungen",
      disabled: vereinCount === 0 || personenCount === 0,
    },
    {
      key: "teilnehmer",
      label: "Teilnehmer",
      path: "/teilnehmer",
      disabled: !active,
    },
    {
      key: "dokumente",
      label: "Dokumente",
      path: "/dokumente",
      disabled: !active,
    },
    {
      key: "verwaltung",
      label: "Verwaltung",
      path: "/verwaltung",
      disabled: false,
    },
  ] as const;

  const finanzBereiche = active?.id
    ? [
        {
          key: "vorbereitung",
          label: "Vorbereitung",
          path: `/veranstaltungen/${active.id}/finanzen/vorbereitung`,
        },
        {
          key: "durchfuehrung",
          label: "Durchführung",
          path: `/veranstaltungen/${active.id}/finanzen/durchfuehrung`,
        },
        {
          key: "auswertung",
          label: "Auswertung",
          path: `/veranstaltungen/${active.id}/finanzen/auswertung`,
        },
      ]
    : [];

  return (
    <Box sx={{ maxWidth: 1040, mx: "auto" }}>
      <MenueHeader contextText={contextText} />

      {loading && <Alert severity="info">Lade Kontext…</Alert>}

      {[
        { title: "Basisdaten", buttons: [allgemeineButtons[0], allgemeineButtons[1], allgemeineButtons[3], allgemeineButtons[2]] },
        { title: "Finanzen", buttons: finanzBereiche.map(b => ({ ...b, disabled: false })) },
        { title: "Konfiguration und erzeugte Dokumente", buttons: [allgemeineButtons[4], allgemeineButtons[5]] },
      ].filter(group => group.buttons.length > 0).map(group => (
        <Paper component="section" aria-label={group.title} variant="outlined" key={group.title}
          sx={{ px: { xs: 2, md: 4 }, py: { xs: 2, md: 2.5 }, mb: 2,
            borderColor: "divider", borderTop: "3px solid", borderTopColor: "text.secondary", boxShadow: "none" }}>
          <Typography component="h2" variant="h6" sx={{ mb: 2, textAlign: "center", fontWeight: 600 }}>{group.title}</Typography>
          <Grid container spacing={1.5} sx={{ maxWidth: 800, mx: "auto" }}>
            {group.buttons.map(btn => (
              <Grid key={btn.key} size={{ xs: 12, sm: 6, md: group.title === "Finanzen" ? 4 : 6 }}>
                <ModuleButton label={btn.label}
                  moduleType={group.title === "Finanzen" ? moduleTypeMap.finanzen : moduleTypeMap[btn.key as keyof typeof moduleTypeMap]}
                  disabled={btn.disabled || loadingStammdaten} onClick={() => navigate(btn.path)} />
              </Grid>
            ))}
          </Grid>
        </Paper>
      ))}
      {!active && <Alert severity="info" sx={{ mb: 2 }}>Keine aktive Veranstaltung ausgewählt. Wählen Sie oben eine Veranstaltung für Teilnehmer, Finanzen und Dokumente.</Alert>}

      <FeedbackFab />
      <ErrorDialog open={!!error} message={error ?? ""} onClose={() => setError(null)} />
    </Box>
  );
};

export default StartMenue;
