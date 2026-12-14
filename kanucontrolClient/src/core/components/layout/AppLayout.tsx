import { useVermietungContext } from "@/vermietung/context/VermietungContext";
import type { ReactNode } from "react";
import { useUnsavedChanges } from "@/core/validation/unsavedChanges";
import { ValidationReturn } from "@/core/validation/ValidationReturn";
import { Alert, Box, CircularProgress } from "@mui/material";
import { useAppContext } from "@/core/components/context/AppContext";
import Navigation from "@/core/components/layout/Nav";
import { Outlet, useLocation, useNavigate } from "react-router-dom";
import BackFooter from "@/core/components/common/BackFooter";
import { Suspense, useEffect, useRef, useState } from "react";
import { VermietungProvider } from "@/vermietung/context/VermietungProvider";

import { BackNavigationProvider } from "@/core/context/BackNavigationProvider";
import { useBackNavigation } from "@/core/context/BackNavigationContext";

function ModuleContent({ children }: { children: ReactNode }) {
  const { active } = useAppContext();
  const { mietobjekt, loading } = useVermietungContext();
  const { pathname } = useLocation();
  const rental = pathname.startsWith("/vermietung");
  if (rental && loading && !mietobjekt) return <CircularProgress aria-label="Mietobjekt wird geladen" />;
  const key = rental ? `vermietung-${mietobjekt?.id ?? "none"}`
    : /^(\/admin|\/fahrten|\/$)/.test(pathname) ? "independent" : active?.id ?? "no-active-event";
  return <Box key={key}>{children}</Box>;
}

function AppLayoutContent() {
  const { active, switching, loading } = useAppContext();
  const navigate = useNavigate();
  const location = useLocation();

  const { handleBack } = useBackNavigation();

  const activeId = active?.id;
  const [draftChanged, setDraftChanged] = useState(false);
  useUnsavedChanges(draftChanged);
  useEffect(() => setDraftChanged(false), [location.pathname, active?.id]);
  useEffect(() => {
    const match = location.pathname.match(/^\/veranstaltungen\/(\d+)(\/finanzen\/.*|\/reisekosten\/.*)$/);
    if (activeId && match && Number(match[1]) !== activeId) {
      navigate(`/veranstaltungen/${activeId}/finanzen/${match[2].includes("reisekosten") ? "fahrkosten" : match[2].split("/").pop()}`, { replace: true });
    }
  }, [activeId, location.pathname, navigate]);
  const requiresEvent = /^\/veranstaltungen\/\d+\/(finanzen|reisekosten)\//.test(location.pathname) || ["/teilnehmer", "/dokumente"].includes(location.pathname);
  const contentRef = useRef<HTMLDivElement>(null);


  const isFahrten = location.pathname.startsWith("/fahrten");
  const modulStart = isFahrten ? "/fahrten" : location.pathname.startsWith("/vermietung") ? "/vermietung" : "/startmenue";
  const modulZurueck = isFahrten ? "Zurück zu Fahrten" : location.pathname.startsWith("/vermietung") ? "Zurück zur Vermietung" : "Zurück zum Startmenü";

  const isStartMenu =
    location.pathname === "/" ||
    location.pathname === "/startmenue" ||
    location.pathname === "/vermietung" ||
    location.pathname === "/fahrten";

  const hideBackButtonOn = [
    "/veranstaltungen",
    "/verwaltung",
    "/dokumente",
    "/vereine",
    "/admin",
    "/personen",
    "/teilnehmer",
  ];

  const hideBackButton =
    hideBackButtonOn.includes(location.pathname) ||
    /^\/veranstaltungen\/\d+\/finanzen\/vorbereitung$/.test(location.pathname) ||
    /^\/veranstaltungen\/\d+\/finanzen\/durchfuehrung$/.test(location.pathname) ||
    /^\/veranstaltungen\/\d+\/finanzen\/auswertung$/.test(location.pathname);

  useEffect(() => {
    contentRef.current?.scrollTo({ top: 0, left: 0 });
  }, [location.pathname]);

  return (
    <VermietungProvider>
      <Box
        sx={{
          display: "grid",
          gridTemplateRows: "auto minmax(0, 1fr) auto",
          height: "100vh",
          "@supports (height: 100dvh)": { height: "100dvh" },
          overflow: "hidden",
        }}
      >
        <Navigation />

        <Box
          component="main"
          onChangeCapture={() => { if (location.pathname.includes("/finanzen/") || location.pathname === "/verwaltung") setDraftChanged(true); }}
          ref={contentRef}
          sx={{
            minHeight: 0,
            minWidth: 0,
            overflow: "auto",
            pt: { xs: 2, md: 4 },
            px: { xs: 2, md: 4 },
            pb: { xs: 2, md: 4 },
          }}
        >
          {switching ? <CircularProgress aria-label="Veranstaltung wird gewechselt" /> : <>
          <ValidationReturn />
          <Suspense fallback={
            <Box role="status" sx={{ display: "flex", justifyContent: "center", py: 4 }}>
              <CircularProgress aria-label="Seite wird geladen" />
            </Box>
          }>
            <ModuleContent>
              {requiresEvent && !active
                ? loading ? <CircularProgress aria-label="Veranstaltung wird geladen" /> : <Alert severity="info">Keine aktive Veranstaltung ausgewählt. Wählen Sie eine Veranstaltung im Kopfbereich.</Alert>
                : <Outlet />}
            </ModuleContent>
          </Suspense>
          </>}
        </Box>

        {!isStartMenu && (
          <BackFooter
            actions={[
              ...(!hideBackButton
                ? [{ label: "Zurück", onClick: () => handleBack(() => navigate(-1)) }]
                : []),
              { label: modulZurueck, path: modulStart },
            ]}
          />
        )}
      </Box>
    </VermietungProvider>
  );
}

export default function AppLayout() {
  return (
    <BackNavigationProvider>
      <AppLayoutContent />
    </BackNavigationProvider>
  );
}
