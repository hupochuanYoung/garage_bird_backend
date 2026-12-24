package com.tothemoon.dto.job;

import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.dto.vehicle.VehicleDTO;
import java.util.List;

public record JobLookupDTO(List<CustomerMatch> customers, List<VehicleMatch> vehicles) {
  public enum Field { NAME, PHONE, REG_NUMBER }
  public record CustomerMatch(CustomerDTO customer, List<VehicleDTO> vehicles) {}
  public record VehicleMatch(VehicleDTO vehicle, List<CustomerDTO> customers) {}
}
