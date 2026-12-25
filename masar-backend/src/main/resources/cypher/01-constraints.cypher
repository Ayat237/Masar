CREATE CONSTRAINT station_id        IF NOT EXISTS FOR (s:Station)        REQUIRE s.stationId IS UNIQUE;
CREATE CONSTRAINT line_id           IF NOT EXISTS FOR (l:Line)           REQUIRE l.lineId IS UNIQUE;
CREATE CONSTRAINT stop_id           IF NOT EXISTS FOR (x:StopOnLine)     REQUIRE x.stopOnLineId IS UNIQUE;
CREATE CONSTRAINT user_id           IF NOT EXISTS FOR (u:User)           REQUIRE u.userId IS UNIQUE;
CREATE CONSTRAINT user_email        IF NOT EXISTS FOR (u:User)           REQUIRE u.email IS UNIQUE;
CREATE CONSTRAINT credential_id     IF NOT EXISTS FOR (c:Credential)     REQUIRE c.id IS UNIQUE;
CREATE CONSTRAINT refresh_hash      IF NOT EXISTS FOR (r:RefreshToken)   REQUIRE r.hash IS UNIQUE;
CREATE CONSTRAINT datasource_name   IF NOT EXISTS FOR (d:DataSource)     REQUIRE d.name IS UNIQUE;
CREATE CONSTRAINT faretable_mode    IF NOT EXISTS FOR (f:FareTable)      REQUIRE (f.mode, f.version) IS UNIQUE;

CREATE FULLTEXT INDEX station_names IF NOT EXISTS FOR (s:Station) ON EACH [s.nameEn, s.nameAr];
CREATE FULLTEXT INDEX line_names    IF NOT EXISTS FOR (l:Line)    ON EACH [l.nameEn, l.nameAr];

CREATE POINT INDEX station_location IF NOT EXISTS FOR (s:Station) ON (s.location);

CREATE INDEX station_status  IF NOT EXISTS FOR (s:Station)    ON (s.status);
CREATE INDEX line_status     IF NOT EXISTS FOR (l:Line)       ON (l.status);
CREATE INDEX stop_sequence   IF NOT EXISTS FOR (x:StopOnLine) ON (x.sequence);
