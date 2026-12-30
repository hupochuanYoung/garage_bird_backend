package com.tothemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.tothemoon.util.PricingCalculator;
import junit.framework.TestCase;
import java.util.*;

public class V7ContractTest extends TestCase {
 public void testRevisionSchemaAndSeeds() throws Exception {
  try (var migration = getClass().getResourceAsStream("/db/migration/V1__init_schema.sql")) {
   assertNotNull(migration);
   String schema = new String(migration.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
   var snapshots = Map.of(
       "request", List.of("customer_snapshot", "vehicle_snapshot"),
       "quote", List.of("garage_snapshot", "customer_snapshot", "vehicle_snapshot"),
       "job", List.of("garage_snapshot", "customer_snapshot", "vehicle_snapshot"),
       "quote_revision", List.of("quote_snapshot", "user_snapshot"),
       "job_status_change", List.of("user_snapshot"),
       "audit_log", List.of("user_snapshot"));
   snapshots.forEach((table, columns) -> {
    int start = schema.indexOf("CREATE TABLE " + table + " (");
    assertTrue(table, start >= 0);
    String definition = schema.substring(start, schema.indexOf("\n);", start));
    for (String column : columns) {
     assertTrue(table + "." + column, definition.contains("\n  " + column + " jsonb"));
    }
   });
   for (String table : List.of("request_item", "quote_item", "job_item")) {
    int start = schema.indexOf("CREATE TABLE " + table + " (");
    String definition = schema.substring(start, schema.indexOf("\n);", start));
    assertTrue(definition.contains("service_snapshot jsonb"));
    assertTrue(definition.contains("unit varchar"));
    assertFalse(definition.contains("service_name varchar"));
    assertFalse(definition.contains("service_category varchar"));
    assertFalse(definition.contains("pricing_type varchar"));
    assertFalse(definition.contains("estimated_minutes integer"));
   }
   assertTrue(schema.contains("UNIQUE (garage_id, quote_id, revision)"));
   assertTrue(schema.contains("FOREIGN KEY (garage_id, quote_id, quoted_revision)"));
   assertTrue(schema.contains("CHECK ((quote_id IS NULL) = (quoted_revision IS NULL))"));
   assertTrue(schema.indexOf("INSERT INTO quote_revision (") > schema.indexOf("INSERT INTO quote_item ("));
   assertTrue(schema.indexOf("INSERT INTO quote_revision (") < schema.indexOf("INSERT INTO job ("));
  }
 }

 public void testPricingRounding(){
  assertEquals(7000L,PricingCalculator.grossCents(3500,200));
  var p=PricingCalculator.line(10000L,150,2300);
  assertEquals(15000L,p.grossCents().longValue());assertEquals(p.grossCents().longValue(),p.netCents()+p.vatCents());
 }
 public void testFixtureCountsAndTenantReferences() throws Exception{
  JsonNode db=new ObjectMapper().readTree(getClass().getResourceAsStream("/garage-v7-fixture.json"));assertEquals(14,db.size());
  Map<String,String> refs=Map.of("garage_id","GARAGE","customer_id","CUSTOMER","vehicle_id","VEHICLE","request_id","REQUEST","quote_id","QUOTE","service_id","GARAGE_SERVICE","job_id","JOB","quote_item_id","QUOTE_ITEM");
  int count=0;var tables=db.fields();while(tables.hasNext()){var table=tables.next();for(JsonNode row:table.getValue()){count++;for(var ref:refs.entrySet()){JsonNode v=row.get(ref.getKey());if(v==null||v.isNull())continue;boolean found=false;for(JsonNode child:db.get(ref.getValue())){if(child.get("id").equals(v)&&(ref.getKey().equals("garage_id")||child.get("garage_id").equals(row.get("garage_id")))){found=true;break;}}assertTrue(table.getKey()+"/"+ref.getKey(),found);}}}
  assertEquals(66,count);
  Set<Long> quoted = new HashSet<>();
  for (JsonNode quote : db.get("QUOTE")) {
    assertTrue(quoted.add(quote.get("request_id").asLong()));
    com.tothemoon.enums.QuoteStatus.valueOf(quote.get("status").asText());
  }
  for (JsonNode request : db.get("REQUEST")) {
    var status = com.tothemoon.enums.RequestStatus.valueOf(request.path("status").asText());
    boolean closed = status == com.tothemoon.enums.RequestStatus.CLOSED;
    assertEquals(closed, request.hasNonNull("closed_reason"));
    assertEquals(closed, request.hasNonNull("closed_at"));
  }
 }
}
