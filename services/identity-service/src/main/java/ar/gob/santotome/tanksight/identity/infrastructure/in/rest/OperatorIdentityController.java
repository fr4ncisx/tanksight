package ar.gob.santotome.tanksight.identity.infrastructure.in.rest;

import ar.gob.santotome.tanksight.identity.application.port.AdminIdentityUseCase;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operator")
public class OperatorIdentityController {

  private final AdminIdentityUseCase adminIdentityUseCase;

  public OperatorIdentityController(AdminIdentityUseCase adminIdentityUseCase) {
    this.adminIdentityUseCase = adminIdentityUseCase;
  }

  @GetMapping("/crews")
  public List<IdentityDtos.CrewMemberResponse> listActiveCrews() {
    return adminIdentityUseCase.listActiveCrews().stream()
        .map(c -> new IdentityDtos.CrewMemberResponse(c.id(), c.fullName()))
        .toList();
  }
}
