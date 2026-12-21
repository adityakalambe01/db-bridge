"use client";

import { Loader2, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Input, Select } from "@/components/ui/input";
import type { MigrationJobStatus } from "../migrations/migration-client";

const STATUS_OPTIONS: Array<"ALL" | MigrationJobStatus> = [
  "ALL", "CREATED", "QUEUED", "RUNNING", "VALIDATING",
  "COMPLETED", "COMPLETED_WITH_WARNINGS", "FAILED", "CANCELLED",
];

type Props = {
  username: string;
  password: string;
  statusFilter: "ALL" | MigrationJobStatus;
  search: string;
  fromDate: string;
  toDate: string;
  loading: boolean;
  onUsername: (v: string) => void;
  onPassword: (v: string) => void;
  onStatus: (v: "ALL" | MigrationJobStatus) => void;
  onSearch: (v: string) => void;
  onFromDate: (v: string) => void;
  onToDate: (v: string) => void;
  onLoad: () => void;
};

export function HistoryFilters(props: Props) {
  return (
    <Card>
      <CardContent className="flex flex-wrap items-end gap-3 p-4">
        <label className="space-y-1 text-xs text-faint">
          <span>Username</span>
          <Input className="w-[140px]" value={props.username} onChange={(e) => props.onUsername(e.target.value)} />
        </label>
        <label className="space-y-1 text-xs text-faint">
          <span>Password</span>
          <Input className="w-[170px]" type="password" value={props.password} onChange={(e) => props.onPassword(e.target.value)} />
        </label>
        <label className="space-y-1 text-xs text-faint">
          <span>Status</span>
          <Select
            className="w-[180px]"
            aria-label="Filter by status"
            value={props.statusFilter}
            onChange={(e) => props.onStatus(e.target.value as "ALL" | MigrationJobStatus)}
          >
            {STATUS_OPTIONS.map((status) => (
              <option key={status} value={status}>{status === "ALL" ? "All statuses" : status}</option>
            ))}
          </Select>
        </label>
        <label className="space-y-1 text-xs text-faint">
          <span>From</span>
          <Input className="w-[155px]" type="date" aria-label="Filter from date" value={props.fromDate} onChange={(e) => props.onFromDate(e.target.value)} />
        </label>
        <label className="space-y-1 text-xs text-faint">
          <span>To</span>
          <Input className="w-[155px]" type="date" aria-label="Filter to date" value={props.toDate} onChange={(e) => props.onToDate(e.target.value)} />
        </label>
        <label className="space-y-1 text-xs text-faint">
          <span>Search ID / def</span>
          <Input className="w-[190px]" placeholder="Search..." aria-label="Search history" value={props.search} onChange={(e) => props.onSearch(e.target.value)} />
        </label>
        <Button variant="secondary" onClick={props.onLoad} disabled={props.loading || !props.username || !props.password}>
          {props.loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <RefreshCw className="h-4 w-4" />}
          Load history
        </Button>
      </CardContent>
    </Card>
  );
}
