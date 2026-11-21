package pl.cinerent.platform;

import java.time.LocalDate;

/** Tenant company of the SaaS platform. */
public record CompanyView(long companyId, String taxId, String name, String deploymentModel,
                          int rentalLimit, int reservationLimit, LocalDate createdOn) {
}
