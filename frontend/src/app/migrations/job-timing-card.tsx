"use client";

import { Clock, Download } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  downloadMigrationReport,
  type MigrationEvent,
  type MigrationTiming,
} from "./migration-client";

type Props = {
  username: string;
  password: string;
  timing: MigrationTiming;
  events: MigrationEvent[];
  onError: (msg: string) => void;
};

export function JobTimingCard({ username, password, timing, events, onError }: Props) {
  function exportFormat(format: "json" | "csv") {
    void downloadMigrationReport(username, password, timing.jobId, format).catch((err) =>
      onError(err instanceof Error ? err.message : "Report download failed.")
    );
  }

  return (
    <Card>
      <CardHeader className="flex flex-row items-center justify-between gap-2">
        <CardTitle className="flex items-center gap-2 text-base">
          <Clock className="h-4 w-4 text-accent-text" /> Timing ({timing.jobId})
        </CardTitle>
        <div className="flex gap-1.5">
          <Button size="sm" variant="outline" onClick={() => exportFormat("json")}>
            <Download className="h-3.5 w-3.5" /> JSON
          </Button>
          <Button size="sm" variant="outline" onClick={() => exportFormat("csv")}>
            <Download className="h-3.5 w-3.5" /> CSV
          </Button>
        </div>
      </CardHeader>
      <CardContent className="space-y-3 text-sm text-secondary">
        <p>
          Elapsed: <strong>{timing.elapsedMillis} ms</strong> · Rate:{" "}
          <strong>{timing.recordsPerSecond ?? "N/A"} rec/s</strong> · ETA:{" "}
          <strong>
            {timing.etaAvailable
              ? `${timing.estimatedRemainingMillis} ms (${timing.confidence})`
              : `Unavailable (${timing.unavailableReason ?? "N/A"})`}
          </strong>
        </p>
        {events.length > 0 && (
          <ul className="space-y-1 border-t border-subtle pt-3 text-xs">
            {events.map((ev) => (
              <li key={ev.id}>
                <code className="text-faint">{ev.occurredAt}</code> [{ev.eventType}]{" "}
                {ev.fromStatus ?? ""} → {ev.toStatus ?? ""} {ev.message ?? ""}
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
