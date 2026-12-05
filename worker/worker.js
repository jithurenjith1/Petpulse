// Wagmiya SOS relay — Cloudflare Worker (free plan, no card).
//
// The app cannot hold a GitHub token: anyone can unzip an APK and take it. So the
// token lives here, on Cloudflare, and the app only holds the shared key below.
// Flow: app -> this Worker -> GitHub repository_dispatch -> send-sos-notifications
//       -> FCM push. Roughly 5-15 seconds end to end.
//
// Secrets to set in the Cloudflare dashboard (Settings -> Variables):
//   WAGMIYA_KEY  a long random string, also pasted into SosDispatch.kt
//   GH_TOKEN     a fine-grained PAT: this repo only, Actions = Read and write
//   GH_OWNER     jithurenjith1
//   GH_REPO      Petpulse

export default {
  async fetch(request, env) {
    if (request.method !== "POST") {
      return new Response("Method not allowed", { status: 405 });
    }
    if (request.headers.get("x-wagmiya-key") !== env.WAGMIYA_KEY) {
      return new Response("Unauthorized", { status: 401 });
    }
    let body;
    try {
      body = await request.json();
    } catch {
      return new Response("Bad JSON", { status: 400 });
    }
    const clip = (v, n) => String(v == null ? "" : v).slice(0, n);
    const payload = {
      petName: clip(body.petName, 60),
      species: clip(body.species, 30),
      lat: Number(body.lat) || 0,
      lng: Number(body.lng) || 0,
      at: Date.now()
    };
    const res = await fetch(
      `https://api.github.com/repos/${env.GH_OWNER}/${env.GH_REPO}/dispatches`,
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${env.GH_TOKEN}`,
          Accept: "application/vnd.github+json",
          "User-Agent": "wagmiya-sos",
          "Content-Type": "application/json"
        },
        body: JSON.stringify({ event_type: "sos-alert", client_payload: payload })
      }
    );
    return new Response(JSON.stringify({ ok: res.ok }), {
      status: res.ok ? 200 : 502,
      headers: { "content-type": "application/json" }
    });
  }
};
