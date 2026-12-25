const fs = require("node:fs");
const origin = process.env.CRM_API_ORIGIN;
if (!origin || !/^https:\/\/[a-z0-9.-]+$/i.test(origin) ||
    new URL(origin).origin !== origin) {
  throw new Error("Set CRM_API_ORIGIN to the Java service HTTPS origin without a trailing slash.");
}
const output = ".vercel/output";
fs.mkdirSync(output, { recursive: true });
fs.cpSync("frontend/dist", output + "/static", { recursive: true });
const routes = [
  { src: "/(api/.*|login|logout|leaflet/.*|ready)$", dest: origin + "/$1" },
  { handle: "filesystem" }
];
fs.writeFileSync(output + "/config.json", JSON.stringify({ version: 3, routes }));
