// Realistic CloudCart traffic for release experiments (report §6.5): product reads, dashboard reads and
// order transactions at a constant arrival rate, so stable and candidate see the same request mix.
//
//   k6 run load-tests/store-traffic.js                       # against http://localhost:8081
//   BASE_URL=http://ingress-nginx-controller.ingress-nginx.svc HOST=cloudcart.lab.local k6 run ...
import http from "k6/http";
import { check } from "k6";

const BASE = __ENV.BASE_URL || "http://localhost:8081";
const HOST = __ENV.HOST || "";
const RATE = Number(__ENV.RATE || 20);
const DURATION = __ENV.DURATION || "10m";

export const options = {
  scenarios: {
    store: {
      executor: "constant-arrival-rate",
      rate: RATE,
      timeUnit: "1s",
      duration: DURATION,
      preAllocatedVUs: Math.max(10, RATE),
      maxVUs: RATE * 8,
    },
  },
  // Thresholds mirror the release gates so a k6 run is itself a pass/fail check.
  thresholds: {
    "http_req_failed{type:read}": ["rate<0.02"],
    "http_req_duration{type:read}": ["p(95)<500"],
    "checks{type:order}": ["rate>0.97"],
  },
};

const headers = HOST ? { Host: HOST } : {};
const json = { ...headers, "Content-Type": "application/json" };

export default function () {
  const r = Math.random();
  if (r < 0.6) {
    const res = http.get(`${BASE}/api/v1/products`, { headers, tags: { type: "read" } });
    check(res, { "products 200": (x) => x.status === 200 }, { type: "read" });
  } else if (r < 0.85) {
    const id = 1 + Math.floor(Math.random() * 5);
    const res = http.get(`${BASE}/api/v1/products/${id}`, { headers, tags: { type: "read" } });
    check(res, { "product 200": (x) => x.status === 200 }, { type: "read" });
  } else {
    const body = JSON.stringify({
      customerId: 1 + Math.floor(Math.random() * 5),
      lines: [{ productId: 1 + Math.floor(Math.random() * 5), quantity: 1 }],
    });
    const res = http.post(`${BASE}/api/v1/orders`, body, { headers: json, tags: { type: "order" } });
    check(res, { "order completed": (x) => x.status === 201 }, { type: "order" });
  }
}
