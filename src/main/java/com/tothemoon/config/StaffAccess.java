package com.tothemoon.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Fail closed until the existing application supplies an authenticated servlet principal and tenant roles.
 */
@Component
public class StaffAccess {
  public String require(HttpServletRequest request, long garageId) {
    if (request.getUserPrincipal() == null)
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Staff authentication required");
    if (!request.isUserInRole("GARAGE_" + garageId) && !request.isUserInRole("GARAGE_" + garageId + "_ADMIN"))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Garage access denied");
    return request.getUserPrincipal().getName();
  }

  public void admin(HttpServletRequest request, long garageId) {
    require(request, garageId);
    if (!request.isUserInRole("GARAGE_" + garageId + "_ADMIN"))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Garage admin permission required");
  }
}
