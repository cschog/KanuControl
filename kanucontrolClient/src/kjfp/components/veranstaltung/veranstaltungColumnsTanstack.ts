import { formatPersonName } from "@/core/utils/personName";
// src/kjfp/components/veranstaltung/veranstaltungColumnsTanstack.ts
import { ColumnDef } from "@tanstack/react-table";
import { VeranstaltungList } from "@/kjfp/types/veranstaltung/VeranstaltungList";

export const veranstaltungColumnsTanstack: ColumnDef<VeranstaltungList>[] = [
  {
    accessorKey: "aktiv",

    header: "Aktiv",

    cell: ({ row }) => (row.original.aktiv ? "✓ Aktiv" : "—"),

    size: 85,
  },

  {
    accessorKey: "name",
    header: "Veranstaltung",
  },

  {
    accessorKey: "typ",
    header: "Typ",
  },

  {
    accessorKey: "beginnDatum",
    header: "Beginn",
  },

  {
    accessorKey: "endeDatum",
    header: "Ende",
  },

  {
    accessorKey: "vereinAbk",
    header: "Verein",
  },

  {
    id: "leitung",
    header: "Leitung",

    cell: ({ row }) => {
      const r = row.original;

      if (!r.leiterName) {
        return "";
      }

      if (!r.leiterVorname) {
        return r.leiterName;
      }

      return `${formatPersonName(r.leiterName, r.leiterVorname)}`;
    },
  },
];
