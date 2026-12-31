package ar.gob.santotome.tanksight.identity.infrastructure.out.mock;

import ar.gob.santotome.tanksight.identity.infrastructure.config.IdentityProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class IdentitySeedLoader {

  private final IdentityProperties properties;
  private final JsonMapper jsonMapper;

  public IdentitySeedLoader(IdentityProperties properties, JsonMapper jsonMapper) {
    this.properties = properties;
    this.jsonMapper = jsonMapper;
  }

  public IdentitySeedFile load() {
    Path path = Path.of(properties.seedPath());
    if (!Files.exists(path)) {
      return new IdentitySeedFile(List.of(), List.of(), List.of());
    }
    try {
      String content = Files.readString(path);
      return jsonMapper.readValue(content, IdentitySeedFile.class);
    } catch (IOException ex) {
      throw new IllegalStateException("Failed to load identity seed file from " + path, ex);
    }
  }
}
