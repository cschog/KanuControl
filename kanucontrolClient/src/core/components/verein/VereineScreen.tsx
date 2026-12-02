import { MemberJsonImportDialog } from "@/core/components/person/import/MemberJsonImportDialog";
import apiClient from "@/core/api/client/apiClient";
import { useLocation } from "react-router-dom";
import { useValidationFieldFocus } from "@/core/validation/useValidationFieldFocus";
import { useUnsavedChanges } from "@/core/validation/unsavedChanges";
import { useEffect, useState, useCallback } from "react";

import { Box, Paper } from "@mui/material";

import { MenueHeader } from "@/core/components/layout/MenueHeader";
import { VereinTable } from "@/core/components/verein/VereinTable";
import { VereinFormView } from "@/core/components/verein/VereinFormView";
import { VereinCreateDialog } from "@/core/components/verein/VereinCreateDialog";
import { VereinCsvImportDialog } from "@/core/components/verein/import/VereinCsvImportDialog";
import { BottomActionBar } from "@/core/components/layout/BottomActionBar";
import { renderLoadingOrError } from "@/core/components/common/loadingOnErrorUtils";

import { ErrorDialog } from "@/core/components/common/ErrorDialog";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { useBackNavigation } from "@/core/context/BackNavigationContext";

import {
  getAllVereine,
  deleteVerein,
  createVerein,
  updateVerein,
} from "@/core/api/services/vereinApi";

import type Verein from "@/core/api/types/verein/VereinFormModel";
import type { VereinSave } from "@/core/api/types/verein/VereinSave";

/* ========================================================= */

export default function VereinScreen() {
  /* ================= STATE ================= */

  const [data, setData] = useState<Verein[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [selected, setSelected] = useState<Verein | null>(null);
  const [editMode, setEditMode] = useState(false);
  const validationLocation = useLocation();
  const requestedId = Number(new URLSearchParams(validationLocation.search).get("editId")) || null;
  useValidationFieldFocus(editMode);

  useUnsavedChanges(editMode);
  const [editData, setEditData] = useState<Verein | null>(null);
  useEffect(() => {
    if (!requestedId) return;
    let current = true;
    apiClient.get<Verein>(`/verein/${requestedId}`).then(({ data: verein }) => {
      if (current) { setSelected(verein); setEditData({ ...verein }); setEditMode(true); }
    }).catch(err => { if (current) setError(getApiErrorMessage(err)); });
    return () => { current = false; };
  }, [requestedId]);


  const [createDialogOpen, setCreateDialogOpen] = useState(false);
  const [jsonImportOpen, setJsonImportOpen] = useState(false);
  const [csvImportOpen, setCsvImportOpen] = useState(false);

  const { setDetailViewOpen } = useBackNavigation();

  /* ========================================================= */
  /* LOAD */
  /* ========================================================= */

  const load = useCallback(async () => {
    try {
      setLoading(true);

      const res = await getAllVereine();

      setData(res);

      setError(null);
    } catch (err: unknown) {
      console.error("Fehler beim Laden der Vereine", err);

      setError(getApiErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  /* ========================================================= */
  /* SELECT */
  /* ========================================================= */

  const handleSelect = (verein: Verein | null) => {
    setSelected(verein);

    setEditMode(false);

    setEditData(null);
  };

  /* ========================================================= */
  /* EDIT */
  /* ========================================================= */

  const handleEdit = () => {
    if (!selected) return;

    setEditData({ ...selected });

    setEditMode(true);
  };

  const handleCancel = () => {
    setEditMode(false);

    setEditData(null);
  };

  /* ========================================================= */
  /* SAVE */
  /* ========================================================= */

  const handleSave = async (payload: VereinSave) => {
    if (!selected?.id) return;

    try {
      const updated = await updateVerein(selected.id, payload);

      await load();

      setSelected(updated);

      setEditMode(false);

      setEditData(null);

      setError(null);
    } catch (err: unknown) {
      console.error("Fehler beim Speichern des Vereins", err);

      setError(getApiErrorMessage(err));
    }
  };

  /* ========================================================= */
  /* DELETE */
  /* ========================================================= */

  const handleDelete = async () => {
    if (!selected?.id) return;

    try {
      await deleteVerein(selected.id);

      await load();

      setSelected(null);

      setError(null);
    } catch (err: unknown) {
      console.error("Fehler beim Löschen des Vereins", err);

      setError(getApiErrorMessage(err));
    }
  };

  /* ========================================================= */
  /* CREATE */
  /* ========================================================= */

  const handleCreate = async (payload: VereinSave) => {
    try {
      const saved = await createVerein(payload);

      setData((prev) => [...prev, saved]);

      setSelected(saved);

      setEditMode(false);

      setEditData(null);

      setCreateDialogOpen(false);

      setError(null);
    } catch (err: unknown) {
      console.error("Fehler beim Anlegen des Vereins", err);

      setError(getApiErrorMessage(err));
    }
  };

  /* ========================================================= */
  /* DERIVED */
  /* ========================================================= */

  const disableEdit = !selected || editMode;

  const disableDelete = !selected || editMode;

  /* ========================================================= */
  /* BACKFOOTER: LISTE ODER DETAILANSICHT */
  /* ========================================================= */

  useEffect(() => {
    setDetailViewOpen(selected !== null);
  }, [selected, setDetailViewOpen]);

  useEffect(() => {
    return () => {
      setDetailViewOpen(false);
    };
  }, [setDetailViewOpen]);

  /* ========================================================= */
  /* UI */
  /* ========================================================= */

  return (
    <Box>
      <MenueHeader headerText={`${data.length} Vereine`} />

      {renderLoadingOrError({
        loading,
        error: null,
      })}

      {/* ===================================================== */}
      {/* LIST VIEW */}
      {/* ===================================================== */}

      {!selected ? (
        <Paper sx={{ p: 2 }}>
          <VereinTable data={data} selectedVerein={selected} onSelectVerein={handleSelect} />
        </Paper>
      ) : (
        <Paper sx={{ p: 2 }}>
          <VereinFormView
            verein={editMode ? editData : selected}
            editMode={editMode}
            onEdit={handleEdit}
            onCancelEdit={handleCancel}
            onSave={handleSave}
            onDelete={handleDelete}
            onBack={() => {
              setSelected(null);
              setEditMode(false);
              setEditData(null);
            }}
            onCsvImport={() => setCsvImportOpen(true)}
            onJsonImport={() => setJsonImportOpen(true)}
            disableEdit={disableEdit}
            disableDelete={disableDelete}
          />
        </Paper>
      )}

      {/* ===================================================== */}
      {/* ACTION BAR */}
      {/* ===================================================== */}

      {!selected && !editMode && (
        <BottomActionBar
          left={[
            {
              label: "Neuer Verein",
              variant: "outlined",
              onClick: () => setCreateDialogOpen(true),
            },
          ]}
        />
      )}

      {/* ===================================================== */}
      {/* DIALOGS */}
      {/* ===================================================== */}

      {selected?.id && (
        <VereinCsvImportDialog
          open={csvImportOpen}
          vereinId={selected.id}
          onClose={() => setCsvImportOpen(false)}
        />
      )}

      {selected?.id && <MemberJsonImportDialog open={jsonImportOpen} verein={{ id: selected.id, name: selected.name, abk: selected.abk }} onClose={() => setJsonImportOpen(false)} onImported={() => {}} />}
      <VereinCreateDialog
        open={createDialogOpen}
        onClose={() => setCreateDialogOpen(false)}
        onCreate={handleCreate}
      />

      <ErrorDialog open={!!error} message={error ?? ""} onClose={() => setError(null)} />
    </Box>
  );
}
