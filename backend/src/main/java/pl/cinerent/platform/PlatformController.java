package pl.cinerent.platform;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Panel of the platform operator (F8). */
@RestController
@RequestMapping("/api/platform")
public class PlatformController {

    private final PlatformRepository platform;

    public PlatformController(PlatformRepository platform) {
        this.platform = platform;
    }

    @GetMapping("/companies")
    public List<CompanyView> companies() {
        return platform.companies();
    }
}
