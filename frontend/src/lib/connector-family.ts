export type ConnectorFamily =
  | "SQL"
  | "DOCUMENT"
  | "KEY_VALUE"
  | "WIDE_COLUMN"
  | "GRAPH"
  | "SEARCH"
  | "TIME_SERIES"
  | "VECTOR";

const CONNECTOR_FAMILY_MAP: Record<string, ConnectorFamily> = {
  postgresql: "SQL",
  mysql: "SQL",
  mariadb: "SQL",
  sqlserver: "SQL",
  sqlite: "SQL",
  oracle: "SQL",
  cockroachdb: "SQL",
  yugabytedb: "SQL",
  tidb: "SQL",
  clickhouse: "SQL",
  duckdb: "SQL",
  snowflake: "SQL",
  bigquery: "SQL",
  mongodb: "DOCUMENT",
  couchdb: "DOCUMENT",
  couchbase: "DOCUMENT",
  firestore: "DOCUMENT",
  documentdb: "DOCUMENT",
  redis: "KEY_VALUE",
  valkey: "KEY_VALUE",
  dynamodb: "KEY_VALUE",
  cassandra: "WIDE_COLUMN",
  scylladb: "WIDE_COLUMN",
  hbase: "WIDE_COLUMN",
  neo4j: "GRAPH",
  arangodb: "GRAPH",
  elasticsearch: "SEARCH",
  opensearch: "SEARCH",
  influxdb: "TIME_SERIES",
  timescaledb: "TIME_SERIES",
  qdrant: "VECTOR",
  milvus: "VECTOR",
  weaviate: "VECTOR",
  pinecone: "VECTOR",
};

export function connectorFamilyFor(connectorId: string): ConnectorFamily {
  const key = connectorId.trim().toLowerCase();
  return CONNECTOR_FAMILY_MAP[key] ?? "SQL";
}

export function isSqlConnector(connectorId: string): boolean {
  return connectorFamilyFor(connectorId) === "SQL";
}
