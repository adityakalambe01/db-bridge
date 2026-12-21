"use client";

import { CheckCircle2, Pencil, SearchCode, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import type { ConnectionProfile } from "./connection-client";

type Props = {
  profiles: ConnectionProfile[];
  onTest: (profile: ConnectionProfile) => void;
  onInspect: (profile: ConnectionProfile) => void;
  onEdit: (profile: ConnectionProfile) => void;
  onDelete: (profile: ConnectionProfile) => void;
};

export function SavedProfilesCard({
  profiles,
  onTest,
  onInspect,
  onEdit,
  onDelete,
}: Props) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>Saved profiles ({profiles.length})</CardTitle>
      </CardHeader>
      <CardContent>
        {profiles.length === 0 ? (
          <p className="text-sm text-muted-text">No profiles loaded yet.</p>
        ) : (
          <ul className="space-y-2">
            {profiles.map((profile) => (
              <li
                key={profile.id}
                className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-subtle bg-input px-4 py-3 text-sm"
              >
                <span className="flex items-center gap-2">
                  <strong className="text-primary">{profile.name}</strong>
                  <Badge variant="secondary">{profile.connectorId}</Badge>
                </span>
                <div className="flex flex-wrap gap-2">
                  <Button size="sm" variant="outline" onClick={() => onTest(profile)}>
                    <CheckCircle2 className="h-3.5 w-3.5" /> Test
                  </Button>
                  <Button size="sm" variant="outline" onClick={() => onInspect(profile)}>
                    <SearchCode className="h-3.5 w-3.5" /> Browse schema
                  </Button>
                  <Button size="sm" variant="outline" onClick={() => onEdit(profile)}>
                    <Pencil className="h-3.5 w-3.5" /> Edit
                  </Button>
                  <Button size="sm" variant="destructive" onClick={() => onDelete(profile)}>
                    <Trash2 className="h-3.5 w-3.5" /> Delete
                  </Button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
