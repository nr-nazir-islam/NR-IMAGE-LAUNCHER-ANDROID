const { Redis } = require("@upstash/redis");

const redis = Redis.fromEnv();
const allowed = new Set(["PING", "DEVICE_STATUS", "REQUEST_LOCATION", "LIST_PICKED_FILES"]);

module.exports = async function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");
  if (req.method !== "POST") return res.status(405).json({ error: "POST required" });

  const secret = process.env.RELAY_API_SECRET;
  if (!secret || req.headers.authorization !== "Bearer " + secret) {
    return res.status(401).json({ error: "Unauthorized" });
  }

  const body = req.body || {};
  const deviceId = String(body.deviceId || "");
  const action = String(body.action || "");
  if (!/^[a-zA-Z0-9_-]{8,64}$/.test(deviceId) || !allowed.has(action)) {
    return res.status(400).json({ error: "Invalid deviceId or unsupported action" });
  }

  if (body.mode === "enqueue") {
    const requestId = crypto.randomUUID();
    const item = { requestId, action, createdAt: Date.now(), status: "pending" };
    await redis.lpush("nr:queue:" + deviceId, JSON.stringify(item));
    await redis.expire("nr:queue:" + deviceId, 300);
    return res.status(202).json({ requestId, status: "pending_approval_on_phone" });
  }

  if (body.mode === "poll") {
    const raw = await redis.rpop("nr:queue:" + deviceId);
    return res.status(200).json({ request: raw ? JSON.parse(raw) : null });
  }

  if (body.mode === "result") {
    const requestId = String(body.requestId || "");
    if (!/^[a-f0-9-]{36}$/.test(requestId)) return res.status(400).json({ error: "Invalid requestId" });
    await redis.set("nr:result:" + requestId, JSON.stringify({
      status: String(body.status || "denied"),
      result: String(body.result || "").slice(0, 3000),
      updatedAt: Date.now()
    }), { ex: 300 });
    return res.status(200).json({ saved: true });
  }

  if (body.mode === "get_result") {
    const requestId = String(body.requestId || "");
    const raw = await redis.get("nr:result:" + requestId);
    return res.status(200).json({ result: raw || null });
  }

  return res.status(400).json({ error: "Invalid mode" });
};
