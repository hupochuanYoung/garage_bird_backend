package com.tothemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.tothemoon.enums.JobStage;
import com.tothemoon.service.JobService;
import com.tothemoon.util.PricingCalculator;
import junit.framework.TestCase;
import java.util.*;

public class V7ContractTest extends TestCase {
 public void testPricingRounding(){
  assertEquals(7000L,PricingCalculator.grossCents(3500,200));
  var p=PricingCalculator.line(10000L,150,2300);
  assertEquals(15000L,p.grossCents().longValue());assertEquals(p.grossCents().longValue(),p.netCents()+p.vatCents());
 }
 public void testStageMachine(){
  assertTrue(JobService.permitted(JobStage.BOOKED,JobStage.CHECKED_IN));
  assertTrue(JobService.permitted(JobStage.IN_PROGRESS,JobStage.ON_HOLD));
  assertTrue(JobService.permitted(JobStage.ON_HOLD,JobStage.IN_PROGRESS));
  assertTrue(JobService.permitted(JobStage.BOOKED,JobStage.COLLECTED));
  assertTrue(JobService.permitted(JobStage.COLLECTED,JobStage.BOOKED));
  assertFalse(JobService.permitted(JobStage.READY,JobStage.READY));
  assertTrue(JobService.permitted(JobStage.IN_PROGRESS,JobStage.CHECKED_IN));
  assertTrue(JobService.permitted(JobStage.READY,JobStage.IN_PROGRESS));
  assertTrue(JobService.permitted(JobStage.COLLECTED,JobStage.READY));
 }
 public void testFixtureCountsAndTenantReferences() throws Exception{
  JsonNode db=new ObjectMapper().readTree(getClass().getResourceAsStream("/garage-v7-fixture.json"));assertEquals(14,db.size());
  Map<String,String> refs=Map.of("garage_id","GARAGE","customer_id","CUSTOMER","vehicle_id","VEHICLE","request_id","REQUEST","quote_id","QUOTE","service_id","GARAGE_SERVICE","job_id","JOB","quote_item_id","QUOTE_ITEM");
  int count=0;var tables=db.fields();while(tables.hasNext()){var table=tables.next();for(JsonNode row:table.getValue()){count++;for(var ref:refs.entrySet()){JsonNode v=row.get(ref.getKey());if(v==null||v.isNull())continue;boolean found=false;for(JsonNode child:db.get(ref.getValue())){if(child.get("id").equals(v)&&(ref.getKey().equals("garage_id")||child.get("garage_id").equals(row.get("garage_id")))){found=true;break;}}assertTrue(table.getKey()+"/"+ref.getKey(),found);}}}
  assertEquals(67,count);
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
