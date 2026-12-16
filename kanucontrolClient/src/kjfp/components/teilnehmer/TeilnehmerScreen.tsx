import { confirmDialog } from "@/core/components/common/applicationDialogs";
import { MemberJsonImportDialog } from "@/core/components/person/import/MemberJsonImportDialog";
import { formatPersonName } from "@/core/utils/personName";
import { useEffect, useState, useCallback } from "react";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { ErrorDialog } from "@/core/components/common/ErrorDialog";
import {
  Box,
  Button,
  Chip,
  MenuItem,
  Typography,
  Paper,
  Grid,
  TextField,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
} from "@mui/material";
import { useTheme } from "@mui/material/styles";
import { useMediaQuery } from "@mui/material";
import ArrowForwardIcon from "@mui/icons-material/ArrowForward";
import ArrowBackIcon from "@mui/icons-material/ArrowBack";
import { SortingState } from "@tanstack/react-table";
import { useAppContext } from "@/core/components/context/AppContext";
import { useDebounce } from "@/core/components/common/reference/hooks";
import { GenericTableTanstack } from "@/core/components/table/GenericTableTanstack";
import { teilnehmerAvailableColumns } from "@/kjfp/components/teilnehmer/teilnehmerAvailableColumns";
import { teilnehmerAssignedColumns } from "@/kjfp/components/teilnehmer/teilnehmerAssignedColumns";
import {
  getAvailablePersons,
  getTeilnehmer,
  addTeilnehmerBulk,
  removeTeilnehmerBulk,
  updateTeilnehmerRolle,
  getGemeinsameTeilnehmer,
  addAllgemeineTeilnehmerBulk,
  setTeilnehmerKjfpZuordnung,
} from "@/kjfp/api/services/teilnehmerApi";
import { PersonList } from "@/core/api/types/person/PersonList";
import { TeilnehmerList } from "@/kjfp/types/TeilnehmerList";
import { radius } from "@/core/theme/ui";
import type { DataStatus } from "@/kjfp/types/common/DataStatus";

export default function TeilnehmerScreen() {
  const { active } = useAppContext();
  const theme = useTheme();
  const isMobile = useMediaQuery(theme.breakpoints.down(1000));

  /* =========================================================
     DATA
     ========================================================= */

  const [jsonImportOpen, setJsonImportOpen] = useState(false);
  const [available, setAvailable] = useState<PersonList[]>([]);
  const [assigned, setAssigned] = useState<TeilnehmerList[]>([]);
  const [selAvailable, setSelAvailable] = useState<PersonList[]>([]);
  const [selAssigned, setSelAssigned] = useState<TeilnehmerList[]>([]);
  const [mobileMode, setMobileMode] = useState<"available" | "assigned">("available");
  const [gemeinsameSicht, setGemeinsameSicht] = useState(false);
  const gemeinsameAnsicht = !!active && (!active.kjfpAktiv || (active.fahrtenAktiv && gemeinsameSicht));
  const [error, setError] = useState<string | null>(null);
  const [roleWarningOpen, setRoleWarningOpen] = useState(false);
  const [pendingRoleChange, setPendingRoleChange] = useState<{
    personId: number;
    current: "L" | "M" | null;
  } | null>(null);

  const pendingTeilnehmer = pendingRoleChange
    ? assigned.find((t) => t.personId === pendingRoleChange.personId)
    : undefined;

  const geschlecht = pendingTeilnehmer?.person?.sex;

  const participantText =
    geschlecht === "W"
      ? "Diese Teilnehmerin"
      : geschlecht === "M"
        ? "Dieser Teilnehmer"
        : "Diese Person";

  const employeeText =
    geschlecht === "W" ? "Mitarbeiterin" : geschlecht === "M" ? "Mitarbeiter" : "Mitarbeitende";

  const pronounText = geschlecht === "W" ? "sie" : geschlecht === "M" ? "ihn" : "die Person";

  /* =========================================================
     SORTING
     ========================================================= */

  const [sortingL, setSortingL] = useState<SortingState>([
    {
      id: "fullname",
      desc: false,
    },
  ]);

  const [sortingR, setSortingR] = useState<SortingState>([
    {
      id: "fullname",
      desc: false,
    },
  ]);

  /* =========================================================
     FILTER
     ========================================================= */

  const [searchL, setSearchL] = useState("");
  const [searchR, setSearchR] = useState("");
  const [fVereinL, setFVereinL] = useState("");
  const [fVereinR, setFVereinR] = useState("");
  const debounceSearchL = useDebounce(searchL, 300);
  const debounceSearchR = useDebounce(searchR, 300);
  const debounceVereinL = useDebounce(fVereinL, 300);
  const debounceVereinR = useDebounce(fVereinR, 300);

  /* =========================================================
     COUNTS
     ========================================================= */

  const [totalAvailable, setTotalAvailable] = useState(0);
  const [totalAssigned, setTotalAssigned] = useState(0);

  /* =========================================================
     RESET
     ========================================================= */

  const [resetLeftSelection, setResetLeftSelection] = useState(0);
  const [resetRightSelection, setResetRightSelection] = useState(0);

  /* =========================================================
     VEREINE
     ========================================================= */

  const availableVereine = Array.from(
    new Set(available.map((p) => p.hauptvereinAbk).filter((v): v is string => !!v)),
  );

  const assignedVereine = Array.from(
    new Set(assigned.map((t) => t.person?.hauptvereinAbk).filter((v): v is string => !!v)),
  );

  /* =========================================================
     LOAD
     ========================================================= */

  const mapSortField = (field: string) => {
    switch (field) {
      case "fullname":
        return "name";

      default:
        return field;
    }
  };

  const load = useCallback(async () => {
    if (!active?.id) return;

    const a = await getAvailablePersons(
      active.id,
      0,
      1000,
      debounceSearchL || undefined,
      debounceVereinL || undefined,
      mapSortField(sortingL[0]?.id ?? "fullname"),
      sortingL[0]?.desc ? "desc" : "asc",
      true, // nur aktive Personen
    );

    setAvailable(a?.content ?? []);

    setTotalAvailable(a?.totalElements ?? 0);

    const b = !gemeinsameAnsicht
      ? await getTeilnehmer(
      active.id,
      0,
      1000,
      debounceSearchR || undefined,
      debounceVereinR || undefined,
      mapSortField(sortingR[0]?.id ?? "fullname"),
      sortingR[0]?.desc ? "desc" : "asc",
      )
      : await getGemeinsameTeilnehmer(active.id).then((content) => ({ content, totalElements: content.length }));

    const matching = b.content.filter((t) => {
      const name = `${formatPersonName(t.person?.name ?? "", t.person?.vorname ?? "", "first")}`.toLowerCase();
      return (!debounceSearchR || name.includes(debounceSearchR.toLowerCase())) &&
        (!debounceVereinR || (t.person?.hauptvereinAbk ?? "").toLowerCase().includes(debounceVereinR.toLowerCase()));
    });
    setAssigned(matching);
    setTotalAssigned(matching.length);
  }, [
    active?.id,
    debounceSearchL,
    debounceSearchR,
    debounceVereinL,
    debounceVereinR,
    sortingL,
    sortingR,
    gemeinsameAnsicht,
  ]);

  useEffect(() => {
    load();
  }, [load]);

  /* =========================================================
     DISTINCT COUNTS
     ========================================================= */

  function countDistinct<T>(arr: T[] | undefined, getKey: (x: T) => string | null | undefined) {
    if (!arr) return 0;

    const set = new Set<string>();

    arr.forEach((x) => {
      const k = getKey(x);

      if (k) set.add(k);
    });

    return set.size;
  }

  const availablePersonCount = totalAvailable;
  const assignedPersonCount = totalAssigned;
  const availableVereinCount = countDistinct(available, (p) => p.hauptvereinAbk);
  const assignedVereinCount = countDistinct(assigned, (t) => t.person?.hauptvereinAbk);

  /* =========================================================
     ACTIONS
     ========================================================= */

  const handleAdd = async () => {
    if (!active?.id || selAvailable.length === 0) return;

    try {
      setError(null);
      const ids = selAvailable.map((p) => p.id);
      if (gemeinsameAnsicht) await addAllgemeineTeilnehmerBulk(active.id, ids);
      else await addTeilnehmerBulk(active.id, ids);

      setSelAvailable([]);
      setResetLeftSelection((v) => v + 1);

      await load();
    } catch (error: unknown) {
      setError(getApiErrorMessage(error));
    }
  };

  const handleRemove = async () => {
    if (!active?.id || selAssigned.length === 0) return;
    if (!(await confirmDialog(`${selAssigned.length} ausgewählte Teilnehmer aus „${active.name}“ entfernen?`, { title: "Teilnehmer entfernen", confirmLabel: "Entfernen", destructive: true }))) return;

    try {
      setError(null);
      await removeTeilnehmerBulk(
        active.id,
        selAssigned.map((p) => p.personId),
      );

      setSelAssigned([]);
      setResetRightSelection((v) => v + 1);

      await load();
    } catch (error: unknown) {
      setError(getApiErrorMessage(error));
    }
  };

  const handleMobileAction = async () => {
    if (mobileMode === "available") {
      await handleAdd();
    } else {
      await handleRemove();
    }
  };

  /* =========================================================
     ROLE CHANGE
     ========================================================= */

  const handleRoleChange = async (current: "L" | "M" | null, personId: number) => {
    if (!active?.id) return;

    // L = Leiter → darf nicht geändert werden
    if (current === "L") return;

    // Von M zurück auf normal → keine Warnung notwendig
    if (current === "M") {
      await changeRole(personId, current, null);
      return;
    }

    // Neuer Mitarbeiter: Alter prüfen
    const teilnehmer = assigned.find((t) => t.personId === personId);

    if (!teilnehmer) return;

    const alter = teilnehmer.alterBeiBeginn;

    if (alter != null && alter < 21) {
      setPendingRoleChange({
        personId,
        current,
      });

      setRoleWarningOpen(true);
      return;
    }

    await changeRole(personId, current, "M");
  };

  const changeRole = async (personId: number, current: "L" | "M" | null, newRole: "M" | null) => {
    if (!active?.id) return;

    setAssigned((prev) =>
      prev.map((t) =>
        t.personId === personId
          ? {
              ...t,
              rolle: newRole,
            }
          : t,
      ),
    );

    try {
      setError(null);
      await updateTeilnehmerRolle(active.id, personId, newRole);
    } catch (error: unknown) {
      // Optimistische Änderung zurücknehmen
      setAssigned((prev) =>
        prev.map((t) =>
          t.personId === personId
            ? {
                ...t,
                rolle: current,
              }
            : t,
        ),
      );

      setError(getApiErrorMessage(error));
    }
  };

  const confirmRoleChange = async () => {
    if (!pendingRoleChange) return;

    const { personId, current } = pendingRoleChange;

    setRoleWarningOpen(false);
    setPendingRoleChange(null);

    await changeRole(personId, current, "M");
  };

  const cancelRoleChange = () => {
    setRoleWarningOpen(false);
    setPendingRoleChange(null);
  };

  const assignedColumns = teilnehmerAssignedColumns({
    onRoleClick: gemeinsameAnsicht ? () => undefined : handleRoleChange,
    showKjfpAssignment: gemeinsameAnsicht && active?.kjfpAktiv,
    onKjfpToggle: gemeinsameAnsicht && active?.kjfpAktiv ? async (row) => {
      try {
        await setTeilnehmerKjfpZuordnung(active.id, row.id, !row.kjfpZugeordnet);
        await load();
      } catch (e: unknown) {
        setError(getApiErrorMessage(e));
      }
    } : undefined,
  });

  const getStatusMarker = (status?: DataStatus) => {
    if (status === "ERROR") {
      return {
        color: "error.main",
        message: "Fehlende Pflichtangaben",
      };
    }

    if (status === "WARNING") {
      return {
        color: "#febf02",
        message: "Empfohlene Angaben fehlen",
      };
    }

    return null;
  };

  /* =========================================================
     RESET
     ========================================================= */

  const resetLeftFilter = () => {
    setSearchL("");

    setFVereinL("");

    setSelAvailable([]);

    setResetLeftSelection((v) => v + 1);
  };

  const resetRightFilter = () => {
    setSearchR("");

    setFVereinR("");

    setSelAssigned([]);

    setResetRightSelection((v) => v + 1);
  };

  /* =========================================================
     NO ACTIVE
     ========================================================= */

  if (!active) {
    return <Typography align="center">Keine aktive Veranstaltung</Typography>;
  }

  const jsonImport = <>
    <Button variant="outlined" sx={{ mb: 2 }} onClick={() => setJsonImportOpen(true)}>Teilnehmer aus JSON importieren</Button>
    <MemberJsonImportDialog open={jsonImportOpen} eventId={active.id} kjfp={!gemeinsameAnsicht && active.kjfpAktiv}
      onClose={() => setJsonImportOpen(false)} onImported={load} />
  </>;

  const roleWarningDialog = (
      <Dialog open={roleWarningOpen} onClose={cancelRoleChange}>
        <DialogTitle>Mitarbeiterrolle ändern?</DialogTitle>

        <DialogContent>
          <Typography>{participantText} ist jünger als 21 Jahre.</Typography>

          <Typography sx={{ mt: 1 }}>
            Wenn{" "}
            {geschlecht === "W"
              ? "sie als Mitarbeiterin"
              : geschlecht === "M"
                ? "er als Mitarbeiter"
                : "die Person als Mitarbeitende"}{" "}
            geführt wird, werden weniger Zuschüsse bewilligt.
          </Typography>

          <Typography sx={{ mt: 1, fontWeight: 600 }}>
            Möchtest du {pronounText} trotzdem als {employeeText} setzen?
          </Typography>
        </DialogContent>

        <DialogActions>
          <Button onClick={cancelRoleChange}>Abbrechen</Button>

          <Button variant="contained" color="warning" onClick={confirmRoleChange}>
            Trotzdem Mitarbeiter
          </Button>
        </DialogActions>
      </Dialog>
  );

  /* =========================================================
     MOBILE
     ========================================================= */

  if (isMobile) {
    return (
      <Box>
        <Typography
          variant="h5"
          sx={{
            mb: 2,
            fontWeight: 600,
          }}
        >
          Teilnehmer — {active.name}
        </Typography>
        {jsonImport}
        {active.kjfpAktiv && active.fahrtenAktiv && (
          <Button size="small" variant="outlined" sx={{ mb: 1 }} onClick={() => setGemeinsameSicht((v) => !v)}>
            {gemeinsameAnsicht ? "KJFP-Teilnehmer anzeigen" : "Alle Veranstaltungsteilnehmer anzeigen"}
          </Button>
        )}

        <Box
          sx={{
            display: "flex",
            flexDirection: "column",
            gap: 1,
            alignItems: "stretch",
          }}
        >
          {/* LISTE */}

          <Box
            sx={{
              flex: 1,
              minWidth: 0,
            }}
          >
            <Paper sx={{ p: 1 }}>
              <Typography
                sx={{
                  mb: 1,
                  fontWeight: 600,
                }}
              >
                {mobileMode === "available"
                  ? `${availablePersonCount} Personen`
                  : `${assignedPersonCount} Teilnehmer`}
              </Typography>

              {/* FILTER */}

              <Box sx={{ mb: 1 }}>
                <TextField
                  size="small"
                  fullWidth
                  label="Suche"
                  value={mobileMode === "available" ? searchL : searchR}
                  onChange={(e) => {
                    if (mobileMode === "available") {
                      setSearchL(e.target.value);
                    } else {
                      setSearchR(e.target.value);
                    }
                  }}
                />
              </Box>

              <Box sx={{ mb: 1 }}>
                <TextField
                  select
                  size="small"
                  fullWidth
                  label="Verein"
                  value={mobileMode === "available" ? fVereinL : fVereinR}
                  onChange={(e) => {
                    if (mobileMode === "available") {
                      setFVereinL(e.target.value);
                    } else {
                      setFVereinR(e.target.value);
                    }
                  }}
                >
                  <MenuItem value="">Alle</MenuItem>

                  {(mobileMode === "available" ? availableVereine : assignedVereine).map((v) => (
                    <MenuItem key={v} value={v}>
                      {v}
                    </MenuItem>
                  ))}
                </TextField>
              </Box>

              <Box display="flex" justifyContent="flex-end" mb={1}>
                <Button
                  size="small"
                  onClick={mobileMode === "available" ? resetLeftFilter : resetRightFilter}
                >
                  Reset
                </Button>
              </Box>

              {/* AVAILABLE */}

              {mobileMode === "available" ? (
                <GenericTableTanstack<PersonList>
                  enableCheckboxSelection
                  data={available}
                  columns={teilnehmerAvailableColumns}
                  resetSelectionTrigger={resetLeftSelection}
                  loading={false}
                  mobileView
                  mobileRenderRow={(row) => {
                    const marker = getStatusMarker(row.dataStatus);

                    return (
                      <Box>
                        <Box
                          sx={{
                            display: "flex",
                            alignItems: "center",
                            gap: 1,
                          }}
                        >
                          {marker && (
                            <Box
                              component="span"
                              title={marker.message}
                              sx={{
                                width: 9,
                                height: 9,
                                borderRadius: "50%",
                                bgcolor: marker.color,
                                flexShrink: 0,
                              }}
                            />
                          )}

                          <Typography fontWeight={600} sx={{ minWidth: 0, overflowWrap: "anywhere" }}>
                            {formatPersonName(row.name, row.vorname)}
                          </Typography>
                        </Box>

                        <Typography variant="body2" color="text.secondary">
                          {row.hauptvereinAbk ?? "-"}
                          {" • "}
                          {row.alter ?? "-"} Jahre
                        </Typography>
                      </Box>
                    );
                  }}
                  onRowSelectionChange={setSelAvailable}
                />
              ) : (
                /* ASSIGNED */
                <GenericTableTanstack<TeilnehmerList>
                  enableCheckboxSelection
                  data={assigned}
                  columns={assignedColumns}
                  resetSelectionTrigger={resetRightSelection}
                  loading={false}
                  mobileView
                  mobileRenderRow={(row) => {
                    const marker = getStatusMarker(row.person?.dataStatus);

                    return (
                      <Box>
                        <Box
                          sx={{
                            display: "flex",
                            alignItems: "center",
                            gap: 1,
                          }}
                        >
                          {marker && (
                            <Box
                              component="span"
                              title={marker.message}
                              sx={{
                                width: 9,
                                height: 9,
                                borderRadius: "50%",
                                bgcolor: marker.color,
                                flexShrink: 0,
                              }}
                            />
                          )}

                          <Typography fontWeight={600} sx={{ minWidth: 0, overflowWrap: "anywhere" }}>
                            {formatPersonName(row.person?.name, row.person?.vorname)}
                          </Typography>
                          {gemeinsameAnsicht && active.kjfpAktiv && (
                            <Chip size="small" label={row.kjfpZugeordnet ? "KJFP" : "Allgemein"} variant={row.kjfpZugeordnet ? "filled" : "outlined"} onClick={(event) => { event.stopPropagation(); setTeilnehmerKjfpZuordnung(active.id, row.id, !row.kjfpZugeordnet).then(load).catch((e: unknown) => setError(getApiErrorMessage(e))); }} />
                          )}
                        </Box>

                        <Box
                          sx={{
                            mt: 0.3,
                            display: "flex",
                            alignItems: "center",
                            gap: 1,
                            flexWrap: "wrap",
                          }}
                        >
                          <Typography variant="body2" color="text.secondary">
                            {row.person?.hauptvereinAbk ?? "-"}
                          </Typography>

                          <Typography
                            variant="body2"
                            color="text.secondary"
                            sx={{
                              whiteSpace: "nowrap",
                            }}
                          >
                            {row.alterBeiBeginn ?? "-"} Jahre
                          </Typography>

                          <Chip
                            size="small"
                            aria-label={row.rolle === "L" ? "Veranstaltungsleitung" : row.rolle === "M" ? "Mitarbeiterrolle entfernen" : "Als Mitarbeiter setzen"}
                            label={row.rolle === "L" ? "L" : row.rolle === "M" ? "M" : "+"}
                            color={row.rolle === "L" ? "secondary" : "default"}
                            variant={row.rolle === "L" ? "filled" : "outlined"}
                            onClick={(event) => { event.stopPropagation(); if (!gemeinsameAnsicht) handleRoleChange(row.rolle ?? null, row.personId); }}
                            sx={{
                              fontWeight: 700,
                              minWidth: 44,
                              height: 44,
                              cursor: row.rolle === "L" ? "default" : "pointer",
                              opacity: row.rolle === "L" ? 0.9 : 1,
                            }}
                          />
                        </Box>
                      </Box>
                    );
                  }}
                  onRowSelectionChange={setSelAssigned}
                />
              )}
            </Paper>
          </Box>

          {/* Mobile Aktionen bleiben ohne seitlichen Platzverlust erreichbar. */}
          <Paper
            elevation={3}
            sx={{ position: "sticky", bottom: 0, zIndex: 2, p: 1, display: "flex", flexDirection: "column", gap: 1 }}
          >
            <Button
              variant="contained"
              color={mobileMode === "available" ? "primary" : "error"}
              onClick={handleMobileAction}
              disabled={mobileMode === "available" ? !selAvailable.length : !selAssigned.length}
            >
              {mobileMode === "available"
                ? `${selAvailable.length} Personen hinzufügen`
                : `${selAssigned.length} Teilnehmer entfernen`}
            </Button>
            <Button
              variant="outlined"
              onClick={() => setMobileMode((m) => (m === "available" ? "assigned" : "available"))}
            >
              {mobileMode === "available" ? "Zugeordnete Teilnehmer anzeigen" : "Verfügbare Personen anzeigen"}
            </Button>
          </Paper>
        </Box>

        <ErrorDialog open={!!error} message={error ?? ""} onClose={() => setError(null)} />
        {roleWarningDialog}
      </Box>
    );
  }

  /* =========================================================
     DESKTOP
     ========================================================= */

  return (
    <Box sx={{ minWidth: 0,
      "& table": { tableLayout: "auto", width: "100%" },
      "& td": { whiteSpace: "normal", overflowWrap: "anywhere" },
      "& th": { whiteSpace: "nowrap" },
      "& th:first-of-type, & td:first-of-type": { width: 44 },
      "@media (max-width: 1399.95px)": {
        "& th, & td": { fontSize: "0.9rem", px: 0.75 },
        "& th:first-of-type, & td:first-of-type": { width: 36 },
        "& .MuiInputBase-root": { fontSize: "0.9rem" },
        "& .MuiInputLabel-root": { fontSize: "0.9rem" },
      },
    }}>
      <Typography
        variant="h5"
        sx={{
          mb: 2,
          fontWeight: 600,
        }}
      >
        Teilnehmer — {active.name}
      </Typography>
      {jsonImport}
      {active.kjfpAktiv && active.fahrtenAktiv && (
        <Button size="small" variant="outlined" sx={{ mb: 1 }} onClick={() => setGemeinsameSicht((v) => !v)}>
          {gemeinsameAnsicht ? "KJFP-Teilnehmer anzeigen" : "Alle Veranstaltungsteilnehmer anzeigen"}
        </Button>
      )}

      <Box sx={{ display: "grid", gap: 2, alignItems: "start",
        gridTemplateColumns: "minmax(0, 1fr) 56px minmax(0, 1fr)",
      }}>
        {/* LEFT */}

        <Box sx={{ minWidth: 0 }}>
          <Paper sx={{ p: 1 }}>
            <Box display="flex" justifyContent="space-between" mb={1}>
              <Typography
                variant="subtitle2"
                sx={{
                  fontWeight: 600,

                  fontSize: {
                    xs: "0.95rem",
                    lg: "1.2rem",
                  },
                }}
              >
                {availablePersonCount} Personen • {availableVereinCount} Verein(e)
              </Typography>

              <Button size="small" onClick={resetLeftFilter}>
                Reset
              </Button>
            </Box>

            <Grid container spacing={1} sx={{ mb: 1 }}>
              <Grid size={8}>
                <TextField
                  size="small"
                  label="Suche (Name / Vorname)"
                  value={searchL}
                  onChange={(e) => setSearchL(e.target.value)}
                  fullWidth
                />
              </Grid>

              <Grid size={4}>
                <TextField
                  select
                  size="small"
                  label="Verein"
                  value={fVereinL}
                  onChange={(e) => setFVereinL(e.target.value)}
                  fullWidth
                >
                  <MenuItem value="">Alle</MenuItem>

                  {availableVereine.map((v) => (
                    <MenuItem key={v} value={v}>
                      {v}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
            </Grid>

            <GenericTableTanstack<PersonList>
              enableCheckboxSelection
              fixedColumnWidths={false}
              data={available}
              columns={teilnehmerAvailableColumns}
              resetSelectionTrigger={resetLeftSelection}
              loading={false}
              onRowSelectionChange={setSelAvailable}
              sorting={sortingL}
              onSortingChange={setSortingL}
            />
          </Paper>
        </Box>

        {/* ACTIONS */}

        <Box sx={{ display: "flex", flexDirection: "column", gap: 2,
          justifyContent: "center", position: "sticky", top: 8, zIndex: 2,
          bgcolor: "background.default", py: 1, borderRadius: radius.dialog,
        }}>
          <Button
            variant="contained"
            color="primary"
            aria-label="Ausgewählte Personen hinzufügen"
            disabled={!selAvailable.length}
            onClick={handleAdd}
            sx={{
              minWidth: 0,

              width: 56,
              height: 72,

              alignSelf: "center",

              borderRadius: radius.dialog,

              boxShadow: 2,

              opacity: selAvailable.length ? 1 : 0.45,
            }}
          >
            <ArrowForwardIcon
              sx={{
                fontSize: 42,

              }}
            />
          </Button>

          <Button
            variant="contained"
            color="error"
            aria-label="Ausgewählte Teilnehmer entfernen"
            disabled={!selAssigned.length}
            onClick={handleRemove}
            sx={{
              minWidth: 0,

              width: 56,
              height: 72,

              alignSelf: "center",

              borderRadius: radius.dialog,

              boxShadow: 2,

              opacity: selAssigned.length ? 1 : 0.45,
            }}
          >
            <ArrowBackIcon
              sx={{
                fontSize: 42,

              }}
            />
          </Button>
        </Box>

        {/* RIGHT */}

        <Box sx={{ minWidth: 0 }}>
          <Paper sx={{ p: 1 }}>
            <Box display="flex" justifyContent="space-between" mb={1}>
              <Typography
                variant="subtitle2"
                sx={{
                  fontWeight: 600,

                  fontSize: {
                    xs: "0.95rem",
                    lg: "1.2rem",
                  },
                }}
              >
                {assignedPersonCount} Teilnehmer • {assignedVereinCount} Verein(e)
              </Typography>

              <Button size="small" onClick={resetRightFilter}>
                Reset
              </Button>
            </Box>

            <Grid container spacing={1} sx={{ mb: 1 }}>
              <Grid size={8}>
                <TextField
                  size="small"
                  label="Suche (Name / Vorname)"
                  value={searchR}
                  onChange={(e) => setSearchR(e.target.value)}
                  fullWidth
                />
              </Grid>

              <Grid size={4}>
                <TextField
                  select
                  size="small"
                  label="Verein"
                  value={fVereinR}
                  onChange={(e) => setFVereinR(e.target.value)}
                  fullWidth
                >
                  <MenuItem value="">Alle</MenuItem>

                  {assignedVereine.map((v) => (
                    <MenuItem key={v} value={v}>
                      {v}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
            </Grid>

            <GenericTableTanstack<TeilnehmerList>
              enableCheckboxSelection
              fixedColumnWidths={false}
              data={assigned}
              columns={assignedColumns}
              resetSelectionTrigger={resetRightSelection}
              loading={false}
              onRowSelectionChange={setSelAssigned}
              sorting={sortingR}
              onSortingChange={setSortingR}
            />
          </Paper>
        </Box>
      </Box>

      <ErrorDialog open={!!error} message={error ?? ""} onClose={() => setError(null)} />

      {roleWarningDialog}
    </Box>
  );
}
