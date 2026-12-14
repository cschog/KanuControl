export default {
  async fetch(request) {
    const url = new URL(request.url);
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
    if (
      url.pathname.startsWith("/api/") ||
      url.pathname.startsWith("/realms/") ||
      url.pathname.startsWith("/resources/")
    ) {
      console.log("➡️ API/Keycloak wird durchgelassen");
      return fetch(request);
    }
    console.log("➡️ Umleitung auf Wartungsseite");
    return Response.redirect("https://zwergpiraten.net/kanucontrol-wartungshinweis/", 302);
  }
};
