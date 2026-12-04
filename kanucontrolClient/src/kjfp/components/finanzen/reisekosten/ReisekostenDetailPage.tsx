import { FormFeedback } from "@/core/components/common/FormFeedback";
import { useFormFeedback } from "@/core/validation/useFormFeedback";
import { errorMessage } from "@/core/validation/formValidation";
import { formatPersonName } from "@/core/utils/personName";
import ReisekostenKontoSelect from "./ReisekostenKontoSelect";
// ReisekostenDetailPage.tsx

import { Alert, Stack, Box, Button, Paper, Typography } from "@mui/material";
import Tooltip from "@mui/material/Tooltip";
import LockIcon from "@mui/icons-material/Lock";
import { useMemo } from "react";
import { useParams } from "react-router-dom";
import { useEffect, useState } from "react";
import FahrtabschnittDialog from "./FahrtabschnittDialog";
import ReisekostenFahrtabschnittTable from "@/kjfp/components/finanzen/reisekosten/ReisekostenFahrtabschnittTable";
import { FahrtabschnittRequest } from "@/kjfp/types/Reisekostenabrechnung";
import Money from "@/core/components/common/Money";
import { useReisekostenabrechnung } from "@/kjfp/hooks/reisekosten/useReisekostenabrechnung";
import { updateReisekostenabrechnung } from "@/kjfp/api/services/reisekostenApi";
import { BottomActionBar } from "@/core/components/layout/BottomActionBar";
import { useNavigate } from "react-router-dom";
import { PersonRef } from "@/core/api/types/person/PersonRef";
import { ReisekostenMitfahrerAutocomplete } from "@/kjfp/components/finanzen/reisekosten/ReisekostenMitfahrerAutocomplete";
import { useTheme } from "@mui/material/styles";
import useMediaQuery from "@mui/material/useMediaQuery";

export default function ReisekostenDetailPage() {
  const feedback = useFormFeedback();
  const navigate = useNavigate();
  const { id } = useParams();
  const abrechnungId = Number(id);
  const [kontoId, setKontoId] = useState<number | null>(null);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [selectedAbschnitt, setSelectedAbschnitt] = useState<FahrtabschnittRequest | null>(null);
  const [fahrtabschnitte, setFahrtabschnitte] = useState<FahrtabschnittRequest[]>([]);
  const { data, isLoading, refetch } = useReisekostenabrechnung(abrechnungId);
  const [mitfahrerPool, setMitfahrerPool] = useState<PersonRef[]>([]);
  const [selectedMitfahrer, setSelectedMitfahrer] = useState<PersonRef | undefined>();
  const theme = useTheme();
  const isMobile = useMediaQuery(theme.breakpoints.down("sm"));

  const excludeIds = useMemo(() => mitfahrerPool.map((p) => p.id), [mitfahrerPool]);

  const sortierteMitfahrer = useMemo(
    () =>
      [...mitfahrerPool].sort(
        (a, b) =>
          a.name.localeCompare(b.name, "de", { sensitivity: "base" }) ||
          a.vorname.localeCompare(b.vorname, "de", { sensitivity: "base" }),
      ),
    [mitfahrerPool],
  );

  useEffect(() => {
    if (!data) {
      return;
    }

    setKontoId(data.finanzGruppeId);
    setFahrtabschnitte(
      data.fahrtabschnitte.map((a) => ({
        id: a.id,
        reihenfolge: a.reihenfolge,
        beschreibung: a.beschreibung ?? "",
        vonPlz: a.vonPlz ?? "",
        vonOrt: a.vonOrt,
        vonCountryCode: a.vonCountryCode ?? null,
        nachPlz: a.nachPlz ?? "",
        nachOrt: a.nachOrt,
        nachCountryCode: a.nachCountryCode ?? null,
        kilometer: a.kilometer,
        anhaenger: a.anhaenger,
        mitfahrerIds: a.mitfahrer.map((m) => m.id),
      })),
    );

    setMitfahrerPool(data.mitfahrer);
  }, [data]);

  if (Number.isNaN(abrechnungId)) {
    return <Alert severity="error">Ungültige Reisekosten-ID</Alert>;
  }

  if (isLoading || !data) {
    return <>Lade...</>;
  }

  const saveToBackend = async (neueFahrtabschnitte: FahrtabschnittRequest[]) => {
    if (kontoId == null) throw new Error("Bitte wählen Sie ein Konto für die Belegnummer.");
    await updateReisekostenabrechnung(abrechnungId, {
      finanzGruppeId: kontoId,
      abrechnungsdatum: data.abrechnungsdatum,
      bemerkung: data.bemerkung ?? "",
      mitfahrerIds: mitfahrerPool.map((p) => p.id),
      fahrtabschnitte: neueFahrtabschnitte,
    });

    await refetch();


  };

  return (
    <Box sx={{ p: { xs: 0, sm: 3 }, minWidth: 0, overflowWrap: "anywhere" }}>
      <FormFeedback message={feedback.message} />
      <Paper sx={{ p: 2, mb: 3 }}>
        <Typography variant="h6">Fahrer: {data.fahrerName}</Typography>
        <Typography sx={{ mb: 2 }}>Belegnummer: {data.belegnummer ?? "Bitte Konto zuordnen und speichern"}</Typography>
        <ReisekostenKontoSelect veranstaltungId={data.veranstaltungId} value={kontoId} onChange={setKontoId} disabled={!!data.belegnummer} />
        <Button
          disabled={kontoId === null || kontoId === data.finanzGruppeId || !!data.belegnummer || feedback.saving}
          onClick={async () => {
            feedback.clear();
            feedback.setSaving(true);
            try {
              await saveToBackend(fahrtabschnitte);
            } catch (error) {
              feedback.fail(errorMessage(error));
            } finally {
              feedback.setSaving(false);
            }
          }}
        >Konto speichern</Button>
      </Paper>
      <Paper sx={{ p: 2, mb: 3 }}>
        <Typography variant="h6" gutterBottom>
          Mitfahrer
        </Typography>

        <Stack spacing={1}>
          {sortierteMitfahrer.map((p) => (
            <Paper
              key={p.id}
              sx={{
                p: 1,
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
              }}
            >
              <span>
                {formatPersonName(p.name, p.vorname)}
              </span>

              <Tooltip
                title={
                  p.verwendetInFahrtabschnitten
                    ? "Mitfahrer wird in einem Fahrtabschnitt verwendet"
                    : "Mitfahrer entfernen"
                }
              >
                <span>
                  <Button
                    color={p.verwendetInFahrtabschnitten ? "inherit" : "error"}
                    size="small"
                    disabled={p.verwendetInFahrtabschnitten}
                    startIcon={p.verwendetInFahrtabschnitten ? <LockIcon /> : undefined}
                    onClick={() =>
                      setMitfahrerPool((current) => current.filter((x) => x.id !== p.id))
                    }
                  >
                    {p.verwendetInFahrtabschnitten ? "Verwendet" : "Entfernen"}
                  </Button>
                </span>
              </Tooltip>
            </Paper>
          ))}
        </Stack>

        <Box sx={{ mt: 2 }}>
          <ReisekostenMitfahrerAutocomplete
            veranstaltungId={data.veranstaltungId}
            value={selectedMitfahrer}
            excludeIds={excludeIds}
            onChange={async (person) => {
              if (!person) {
                setSelectedMitfahrer(undefined);
                return;
              }

              if (mitfahrerPool.some((p) => p.id === person.id)) {
                setSelectedMitfahrer(undefined);
                return;
              }

              const neuerPool = [...mitfahrerPool, person];

              feedback.clear();
              try {

              await updateReisekostenabrechnung(abrechnungId, {
                finanzGruppeId: kontoId,
      abrechnungsdatum: data.abrechnungsdatum,
                bemerkung: data.bemerkung ?? "",
                mitfahrerIds: neuerPool.map((p) => p.id),
                fahrtabschnitte,
              });

              await refetch();

              setMitfahrerPool(neuerPool);
              setSelectedMitfahrer(undefined);
              } catch (error) { feedback.fail(errorMessage(error)); }
            }}
          />
        </Box>
      </Paper>
      {!isMobile && (
        <Typography variant="h5" gutterBottom>
          Fahrkostenabrechnung
        </Typography>
      )}
      <Paper sx={{ p: 2, mb: 3 }}>
        {isMobile ? (
          <>
            {/* Mobile Layout */}
            <Stack spacing={2} sx={{ overflowWrap: "anywhere", "& .MuiStack-root > .MuiBox-root": { minWidth: 0 } }}>
              <Box>
                <Typography variant="caption" color="text.secondary">Datum</Typography>
                <Typography variant="body1">{data.abrechnungsdatum}</Typography>
              </Box>
              <Stack direction="row" spacing={3}>
                <Box flex={1}>
                  <Typography variant="caption" color="text.secondary">
                    Fahrer
                  </Typography>
                  <Typography variant="body1" fontWeight={600}>
                    {data.fahrerName}
                  </Typography>
                </Box>

                <Box flex={1}>
                  <Typography variant="caption" color="text.secondary">
                    Veranstaltung
                  </Typography>
                  <Typography variant="body1" fontWeight={600}>
                    {data.veranstaltungName}
                  </Typography>
                </Box>
              </Stack>

              <Stack direction="row" spacing={3}>
                <Box flex={1}>
                  <Typography variant="caption" color="text.secondary">
                    Gesamtkilometer
                  </Typography>
                  <Typography variant="body1" fontWeight={600}>
                    {data.gesamtKilometer} km
                  </Typography>
                </Box>

                <Box flex={1}>
                  <Typography variant="caption" color="text.secondary">
                    Gesamtbetrag
                  </Typography>
                  <Typography>
                    <Money value={data.gesamtBetrag} variant="body1" sx={{ fontWeight: 600 }} />
                  </Typography>
                </Box>
              </Stack>

              {data.bemerkung && (
                <Box>
                  <Typography variant="caption" color="text.secondary">
                    Bemerkung
                  </Typography>

                  <Typography variant="body1" fontWeight={600}>
                    {data.bemerkung}
                  </Typography>
                </Box>
              )}
            </Stack>
          </>
        ) : (
          <>
            {/* Desktop Layout */}
            <Stack direction="row" spacing={4} flexWrap="wrap" sx={{ mt: 2 }}>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Fahrer
                </Typography>
                <Typography variant="body1" fontWeight={600}>
                  {data.fahrerName}
                </Typography>
              </Box>

              <Box>
                <Typography variant="caption" color="text.secondary">
                  Veranstaltung
                </Typography>
                <Typography variant="body1" fontWeight={600}>
                  {data.veranstaltungName}
                </Typography>
              </Box>

              <Box>
                <Typography variant="caption" color="text.secondary">
                  Datum
                </Typography>
                <Typography variant="body1" fontWeight={600}>
                  {data.abrechnungsdatum}
                </Typography>
              </Box>
            </Stack>

            <Stack direction="row" spacing={4} flexWrap="wrap" sx={{ mt: 2 }}>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Gesamtkilometer
                </Typography>
                <Typography variant="body1" fontWeight={600}>
                  {data.gesamtKilometer} km
                </Typography>
              </Box>

              <Box>
                <Typography variant="caption" color="text.secondary">
                  Gesamtbetrag
                </Typography>
                <Typography>
                  <Money value={data.gesamtBetrag} variant="body1" sx={{ fontWeight: 600 }} />
                </Typography>
              </Box>

              {data.bemerkung && (
                <Box>
                  <Typography variant="caption" color="text.secondary">
                    Bemerkung
                  </Typography>
                  <Typography variant="body1" fontWeight={600}>
                    {data.bemerkung}
                  </Typography>
                </Box>
              )}
            </Stack>
          </>
        )}
      </Paper>

      <Typography variant="h6" gutterBottom>
        Fahrtabschnitte
      </Typography>

      <ReisekostenFahrtabschnittTable
        data={fahrtabschnitte}
        onEdit={(abschnitt) => {
          setSelectedAbschnitt(abschnitt);
          setDialogOpen(true);
        }}
        onDelete={async (abschnitt) => {
          const neueListe = fahrtabschnitte.filter((a) => a.id !== abschnitt.id);

          await saveToBackend(neueListe).catch(error => feedback.fail(errorMessage(error)));
        }}
      />

      <FahrtabschnittDialog
        kontoId={kontoId}
        onKontoChange={data.belegnummer ? undefined : setKontoId}
        open={dialogOpen}
        veranstaltungId={data.veranstaltungId}
        mitfahrerPool={mitfahrerPool}
        initialData={selectedAbschnitt}
        onClose={() => {
          setDialogOpen(false);

          setSelectedAbschnitt(null);
        }}
        onSave={async (dto) => {
          let neueListe: FahrtabschnittRequest[];

          if (selectedAbschnitt) {
            neueListe = fahrtabschnitte.map((a) => (a.id === dto.id ? dto : a));
          } else {
            neueListe = [
              ...fahrtabschnitte,
              {
                ...dto,
                reihenfolge: Math.max(0, ...fahrtabschnitte.map((a) => a.reihenfolge)) + 1,
              },
            ];
          }

          await saveToBackend(neueListe);

          setDialogOpen(false);
        }}
      />
      <BottomActionBar
        left={[
          {
            label: "Zurück",
            variant: "outlined",
            onClick: () =>
              navigate(`/veranstaltungen/${data.veranstaltungId}/finanzen/durchfuehrung`),
          },
          {
            label: "Fahrtabschnitt hinzufügen",
            variant: "contained",
            onClick: () => {
              setSelectedAbschnitt(null);
              setDialogOpen(true);
            },
          },
        ]}
      />
    </Box>
  );
}
