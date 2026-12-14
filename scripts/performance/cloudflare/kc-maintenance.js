export default {
  async fetch(request) {
    const url = new URL(request.url);
    // These paths already bypass maintenance; avoid the external status roundtrip.
    if (
      url.pathname.startsWith("/api/") ||
      url.pathname.startsWith("/realms/") ||
      url.pathname.startsWith("/resources/")
    ) {
      console.log("➡️ API/Keycloak wird durchgelassen");
      return fetch(request);
    }
    // Check only full HTML navigations (opening KC, reload, or direct deep link).
    // Fetch/XHR, modules, service workers and assets never need the external status.
    const destination = request.headers.get("Sec-Fetch-Dest");
    const mode = request.headers.get("Sec-Fetch-Mode");
    const acceptsHtml = /(?:^|,)\s*text\/html(?:\s*;|\s*,|\s*$)/i.test(request.headers.get("Accept") || "");
    const navigation = destination === "document" || destination === "iframe" || destination === "frame" ||
      mode === "navigate" || (!destination && !mode && acceptsHtml);
    if (!((request.method === "GET" || request.method === "HEAD") && navigation)) {
      return fetch(request);
    }
    console.log("==================================");
    console.log("Request:", url.pathname);
    let status = { maintenance: false };
    try {
      const response = await fetch("https://zwergpiraten.net/kc/status.json", {
        cf: { cacheTtl: 0, cacheEverything: false },
        headers: { "Cache-Control": "no-cache" }
      });
      console.log("status.json HTTP:", response.status);
      status = await response.json();
      console.log("maintenance :", status.maintenance);
      console.log("title       :", status.title);
      console.log("version     :", status.version);
    } catch (err) {
      console.log("status.json konnte nicht geladen werden");
      console.log(err.toString());
    }
    if (!status.maintenance) {
      console.log("➡️ Normaler Betrieb");
      return fetch(request);
    }
    console.log("🟡 Wartungsmodus aktiv");
    console.log("➡️ Umleitung auf Wartungsseite");
    return Response.redirect("https://zwergpiraten.net/kanucontrol-wartungshinweis/", 302);
  }
};
