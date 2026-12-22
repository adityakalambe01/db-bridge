"use client";

import { CheckCircle2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Select } from "@/components/ui/input";
import type { ConnectionProfile } from "./connection-client";

type Props = {
  profiles: ConnectionProfile[];
  sourceId: string;
  targetId: string;
  disabled: boolean;
  onSourceChange: (value: string) => void;
  onTargetChange: (value: string) => void;
  onTest: () => void;
};

export function EndpointTestCard({
  profiles,
  sourceId,
  targetId,
  disabled,
  onSourceChange,
  onTargetChange,
  onTest,
}: Props) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>Independent source / target pre-flight test</CardTitle>
        <CardDescription>Verify both endpoints separately before discovery or migration.</CardDescription>
      </CardHeader>
      <CardContent className="grid gap-3 md:grid-cols-3">
        <Select aria-label="Source profile" value={sourceId} onChange={(e) => onSourceChange(e.target.value)}>
          <option value="">Select source</option>
          {profiles.map((p) => (
            <option key={p.id} value={p.id}>{p.name} ({p.connectorId})</option>
          ))}
        </Select>
        <Select aria-label="Target profile" value={targetId} onChange={(e) => onTargetChange(e.target.value)}>
          <option value="">Select target</option>
          {profiles.map((p) => (
            <option key={p.id} value={p.id}>{p.name} ({p.connectorId})</option>
          ))}
        </Select>
        <Button type="button" variant="secondary" onClick={onTest} disabled={disabled}>
          <CheckCircle2 className="h-4 w-4" /> Test both endpoints
        </Button>
      </CardContent>
    </Card>
  );
}
