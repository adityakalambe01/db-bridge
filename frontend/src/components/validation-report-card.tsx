"use client";

import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";

export type DocumentValidationReportView = {
  level: string;
  sourceProvider: string;
  targetProvider: string;
  dryRun: boolean;
  passed: boolean;
  sourceRowCount: number;
  targetDocCount: number;
  missingKeys: number;
  missingReferences: number;
  failedDocs: number;
  excludedFields: string[];
  unsupportedConstraints: string[];
  warnings: string[];
};

export function ValidationReportCard({
  report,
}: {
  report: DocumentValidationReportView;
}) {
  return (
    <Card>
      <CardHeader className="pb-2">
        <div className="flex items-center justify-between gap-2">
          <CardTitle className="text-base">
            Validation: {report.sourceProvider} → {report.targetProvider}
          </CardTitle>
          <Badge variant="outline">
            {report.dryRun ? "DRY RUN" : report.passed ? "PASSED" : "FAILED"}
          </Badge>
        </div>
      </CardHeader>
      <CardContent className="space-y-2 text-xs">
        <p className="text-muted-foreground">
          Level: {report.level} · Source rows: {report.sourceRowCount} · Target docs:{" "}
          {report.targetDocCount} · Missing keys: {report.missingKeys} · Missing refs:{" "}
          {report.missingReferences} · Failed docs: {report.failedDocs}
        </p>
        {report.excludedFields.length > 0 && (
          <p>Excluded fields: {report.excludedFields.join(", ")}</p>
        )}
        {report.unsupportedConstraints.length > 0 && (
          <p>Unsupported constraints: {report.unsupportedConstraints.join(", ")}</p>
        )}
        {report.warnings.length > 0 && (
          <ul className="list-disc pl-4 text-amber-700">
            {report.warnings.map((w, i) => (
              <li key={i}>{w}</li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
