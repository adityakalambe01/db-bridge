"use client";

import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";

export type ShapeProfileView = {
  collection: string;
  documentsScanned: number;
  completeScan: boolean;
  approximate: boolean;
  mixedTypePaths?: string[];
  quarantinedCount?: number;
  warnings: string[];
};

export function ShapeProfileCard({ profile }: { profile: ShapeProfileView }) {
  const mixed = profile.mixedTypePaths ?? [];
  return (
    <Card>
      <CardHeader className="pb-2">
        <div className="flex items-center justify-between gap-2">
          <CardTitle className="text-base">Shape Profile: {profile.collection}</CardTitle>
          <Badge variant="outline">
            {profile.approximate ? "APPROXIMATE" : profile.completeScan ? "COMPLETE" : "PARTIAL"}
          </Badge>
        </div>
      </CardHeader>
      <CardContent className="space-y-2 text-xs">
        <p className="text-muted-foreground">
          Scanned: {profile.documentsScanned} docs
          {typeof profile.quarantinedCount === "number"
            ? ` · Quarantined: ${profile.quarantinedCount}`
            : ""}
        </p>
        {mixed.length > 0 && (
          <p>Mixed-type paths requiring decision: {mixed.join(", ")}</p>
        )}
        {profile.warnings.length > 0 && (
          <ul className="list-disc pl-4 text-amber-700">
            {profile.warnings.map((w, i) => (
              <li key={i}>{w}</li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
