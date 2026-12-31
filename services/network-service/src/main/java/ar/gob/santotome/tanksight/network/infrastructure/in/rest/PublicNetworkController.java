package ar.gob.santotome.tanksight.network.infrastructure.in.rest;

import ar.gob.santotome.tanksight.network.application.port.NetworkCatalogUseCase;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.application.query.PublicScheduledCutView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public")
public class PublicNetworkController {

  private final NetworkCatalogUseCase catalogUseCase;

  public PublicNetworkController(NetworkCatalogUseCase catalogUseCase) {
    this.catalogUseCase = catalogUseCase;
  }

  @GetMapping("/scheduled-cuts")
  public PagedView<PublicScheduledCutView> listScheduledCuts(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "false") boolean activeOnly) {
    return catalogUseCase.listPublicScheduledCuts(page, size, activeOnly);
  }
}
