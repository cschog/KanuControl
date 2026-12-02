import React, { useState } from "react";
import { Box, Typography } from "@mui/material";
import Verein from "@/core/api/types/verein/VereinFormModel";
import { VereinBaseForm } from "./form/VereinBaseForm";
import { VereinActionBar } from "./VereinActionBar";
import { useVereinForm } from "./hooks/useVereinForm";
import ConfirmDeleteDialog from "@/core/components/common/ConfirmDeleteDialog";
import { VereinSave } from "@/core/api/types/verein/VereinSave";

interface VereinFormViewProps {
  verein: Verein | null;
  editMode: boolean;

  onEdit: () => void;
  onCancelEdit: () => void;
  onSave: (verein: VereinSave) => Promise<void>;
  onDelete: () => void;
  onBack: () => void;

  onCsvImport?: () => void;
  onJsonImport?: () => void;

  disableEdit: boolean;
  disableDelete: boolean;
}

export const VereinFormView: React.FC<VereinFormViewProps> = ({
  verein,
  editMode,
  onEdit,
  onCancelEdit,
  onSave,
  onDelete,
  onBack,
  onCsvImport,
  onJsonImport,
  disableEdit,
  disableDelete,
}) => {
  const { form, update, buildSavePayload } = useVereinForm(verein);
  const [confirmOpen, setConfirmOpen] = useState(false);

  if (!verein || !form) {
    return (
      <Typography align="center" sx={{ mt: 4 }} color="text.secondary">
        Bitte wählen Sie einen Verein aus.
      </Typography>
    );
  }

  return (
    <>
      {/* ================= FORM ================= */}
      <Box
        display="grid"
        gridTemplateColumns={{
          xs: "1fr",
          sm: "repeat(2, 1fr)",
          lg: "repeat(4, 1fr)", // 🔑 HIER die Spalten!
        }}
        gap={2}
        sx={{ mt: 2 }}
      >
        <VereinBaseForm
          form={form}
          editMode={editMode}
          mode="edit"
          onChange={update}
          fieldStatus={verein.dataStatus?.fields}
        />
      </Box>

      {/* ================= ACTION BAR ================= */}
      <VereinActionBar
        editMode={editMode}
        onEdit={onEdit}
        onCancelEdit={onCancelEdit}
        onSave={async () => {
          const payload = buildSavePayload();
          if (payload) await onSave(payload);
        }}
        onDelete={() => setConfirmOpen(true)}
        onBack={onBack}
        onCsvImport={onCsvImport}
        onJsonImport={onJsonImport}
        disableEdit={disableEdit}
        disableDelete={disableDelete}
      />

      {/* ================= DELETE ================= */}
      <ConfirmDeleteDialog
        open={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={onDelete}
        description={`Soll der Verein „${verein.name}“ wirklich gelöscht werden?`}
      />
    </>
  );
};
