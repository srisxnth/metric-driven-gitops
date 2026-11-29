import { Badge } from "@gitops/design-system";
import type { Order } from "../api/types";

export function OrderStatus({ status }: { status: Order["status"] }) {
  return status === "COMPLETED" ? <Badge tone="success">Completed</Badge> : <Badge tone="danger">Failed</Badge>;
}
