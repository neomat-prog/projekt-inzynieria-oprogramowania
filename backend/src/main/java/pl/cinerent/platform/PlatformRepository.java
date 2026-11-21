package pl.cinerent.platform;

import java.util.List;
import org.springframework.stereotype.Repository;
import pl.cinerent.common.db.PlsqlCalls;

/** COMPANY has no VPD policy; it is reached only through PKG_PLATFORM. */
@Repository
public class PlatformRepository {

    private final PlsqlCalls calls;

    public PlatformRepository(PlsqlCalls calls) {
        this.calls = calls;
    }

    public List<CompanyView> companies() {
        return calls.cursorFunction("pkg_platform.list_companies", (rs, i) -> new CompanyView(
            rs.getLong("company_id"),
            rs.getString("tax_id"),
            rs.getString("name"),
            rs.getString("deployment_model"),
            rs.getInt("rental_limit"),
            rs.getInt("reservation_limit"),
            rs.getDate("created_on").toLocalDate()));
    }
}
