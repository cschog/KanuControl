// src/components/finanzen/reisekosten/ReisekostenFahrtabschnittTable.tsx

import { useMemo } from "react";

import { Box, IconButton, Stack, Tooltip, Typography } from "@mui/material";

import EditIcon from "@mui/icons-material/Edit";
import DeleteIcon from "@mui/icons-material/Delete";

import { ColumnDef } from "@tanstack/react-table";

import { GenericTableTanstack } from "@/core/components/table/GenericTableTanstack";

import { FahrtabschnittRequest } from "@/kjfp/types/Reisekostenabrechnung";

interface Props {
  data: FahrtabschnittRequest[];

  onEdit: (abschnitt: FahrtabschnittRequest) => void;

  onDelete: (abschnitt: FahrtabschnittRequest) => void;
}

export default function ReisekostenFahrtabschnittTable({ data, onEdit, onDelete }: Props) {
  const columns = useMemo<ColumnDef<FahrtabschnittRequest>[]>(
    () => [
      {
        accessorKey: "reihenfolge",
        header: "#",
        size: 50,
      },

      {
        accessorKey: "vonOrt",
        header: "Von",
      },

      {
        accessorKey: "nachOrt",
        header: "Nach",
      },

      {
        accessorKey: "beschreibung",
        header: "Bemerkung",
        cell: ({ row }) => (
          <Typography variant="body2" sx={{ whiteSpace: "pre-wrap", overflowWrap: "anywhere", minWidth: 0 }}>
            {row.original.beschreibung}
          </Typography>
        ),
      },

      {
        accessorKey: "kilometer",
        header: "km",
        size: 80,
        meta: {
          align: "right",
        },
      },

      {
        id: "mitfahrer",
        header: "Mitfahrer",
        size: 90,
        meta: {
          align: "center",
        },
        cell: ({ row }) => <Box textAlign="center">{row.original.mitfahrerIds?.length ?? 0}</Box>,
      },

      {
        accessorKey: "anhaenger",
        header: "Hänger",
        cell: ({ row }) => (row.original.anhaenger ? "Ja" : "Nein"),
      },

      {
        id: "actions",
        header: "",
        size: 70,

        cell: ({ row }) => (
          <Stack direction="row" spacing={0}>
            <Tooltip title="Ändern">
              <IconButton aria-label="Fahrtabschnitt bearbeiten" size="small" onClick={() => onEdit(row.original)}>
                <EditIcon fontSize="small" />
              </IconButton>
            </Tooltip>

            <Tooltip title="Löschen">
              <IconButton aria-label="Fahrtabschnitt löschen" size="small" onClick={() => onDelete(row.original)}>
                <DeleteIcon fontSize="small" />
              </IconButton>
            </Tooltip>
          </Stack>
        ),
      },
    ],
    [onEdit, onDelete],
  );

  return (
    <GenericTableTanstack<FahrtabschnittRequest>
      data={data}
      columns={columns}
      loading={false}
      height={450}
      fixedColumnWidths={false}
      mobileRenderRow={(row) => (
        <Box display="flex" justifyContent="space-between" alignItems="flex-start" gap={1} sx={{ minWidth: 0 }}>
          <Box sx={{ minWidth: 0, flex: 1 }}>
            <Typography fontWeight={600}>
              {row.vonOrt} → {row.nachOrt}
            </Typography>

            <Typography variant="body2">
              {row.kilometer} km · {row.mitfahrerIds?.length ?? 0} Mitfahrer
            </Typography>

            <Typography variant="body2">Anhänger: {row.anhaenger ? "Ja" : "Nein"}</Typography>
            {row.beschreibung?.trim() && (
              <Typography variant="body2" sx={{ whiteSpace: "pre-wrap", overflowWrap: "anywhere" }}>
                {row.beschreibung}
              </Typography>
            )}
          </Box>

          <Stack direction="row" spacing={0.5} sx={{ flexShrink: 0 }}>
            <IconButton aria-label="Fahrtabschnitt bearbeiten" size="small" onClick={() => onEdit(row)}>
              <EditIcon fontSize="small" />
            </IconButton>

            <IconButton aria-label="Fahrtabschnitt löschen" size="small" color="error" onClick={() => onDelete(row)}>
              <DeleteIcon fontSize="small" />
            </IconButton>
          </Stack>
        </Box>
      )}
    />
  );
}
