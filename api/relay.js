const { Redis } = require("@upstash/redis");
const crypto = require("crypto");

const redis = Redis.fromEnv();
const allowed = new Set(["PING", "DEVICE_STATUS", "REQUEST_LOCATION", "LIST_PICKED_FILES"]);
const idPattern = /^[a-zA-Z0-9_-]{8,64}$/;

module.exports = async function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  if (req.method !== "POST") return res.status(405).json({ error: "POST required" });

  try {
    const body = req.body || {};

    // Pairing exchanges a one-time administrator pairing code for a random device token.
    if (body.mode === "pair") {
      const configured = process.env.RELAY_PAIRING_CODE;
      if (!configured || typeof body.pairCode !== "string" || body.pairCode !== configured) {
        return res.status(401).json({ error: "Invalid pairing code" });
      }
      const deviceId = "nr_" + crypto.randomBytes(12).toString("hex");
      const token = crypto.randomBytes(32).toString("hex");
      await redis.set("nr:device-token:" + token, deviceId, { ex: 60 * 60 * 24 * 90 });
      return res.status(200).json({ deviceId, token, expiresIn: 7776000 });
    }

    const auth = req.headers.authorization || "";
    const token = auth.startsWith("Bearer ") ? auth.slice(7) : "";
    if (!/^[a-f0-9]{64}$/.test(token)) return res.status(401).json({ error: "Device authentication required" });
    const deviceId = await redis.get("nr:device-token:" + token);
    if (!deviceId) return res.status(401).json({ error: "Invalid or expired device token" });

    const requestedDevice = String(body.deviceId || "");
    if (requestedDevice !== deviceId || !idPattern.test(requestedDevice)) {
      return res.status(403).json({ error: "Device mismatch" });
    }
    const queueKey = "nr:queue:" + deviceId;

    if (body.mode === "enqueue") {
      const action = String(body.action || "");
      if (!allowed.has(action)) return res.status(400).json({ error: "Unsupported action" });
      const requestId = crypto.randomUUID();
      const item = { requestId, action, createdAt: Date.now(), status: "pending" };
      await redis.lpush(queueKey, JSON.stringify(item));
      await redis.expire(queueKey, 300);
      return res.status(202).json({ requestId, status: "pending_phone_approval" });
    }

    if (body.mode === "poll") {
      const raw = await redis.rpop(queueKey);
      await redis.set("nr:device-seen:" + deviceId, String(Date.now()), { ex: 120 });
      return res.status(200).json({ request: raw ? JSON.parse(raw) : null });
    }

    if (body.mode === "result") {
      const requestId = String(body.requestId || "");
      if (!/^[a-f0-9-]{36}$/.test(requestId)) return res.status(400).json({ error: "Invalid requestId" });
      await redis.set("nr:result:" + requestId, JSON.stringify({
        deviceId,
        status: body.status === "approved" ? "approved" : "denied",
        result: String(body.result || "").slice(0, 3000),
        updatedAt: Date.now()
      }), { ex: 300 });
      return res.status(200).json({ saved: true });
    }

    if (body.mode === "get_result") {
      const requestId = String(body.requestId || "");
      if (!/^[a-f0-9-]{36}$/.test(requestId)) return res.status(400).json({ error: "Invalid requestId" });
      const raw = await redis.get("nr:result:" + requestId);
      if (!raw) return res.status(200).json({ result: null });
      const result = typeof raw === "string" ? JSON.parse(raw) : raw;
      if (result.deviceId !== deviceId) return res.status(403).json({ error: "Request belongs to another device" });
      return res.status(200).json({ result });
    }

    if (body.mode === "status") {
      const seen = await redis.get("nr:device-seen:" + deviceId);
      return res.status(200).json({ deviceId, online: !!seen, lastSeen: seen ? Number(seen) : null });
    }
    return res.status(400).json({ error: "Invalid mode" });
  } catch (error) {
    return res.status(500).json({ error: "Relay unavailable" });
  }
};
