package ar.gob.santotome.tanksight.complaints;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ComplaintsServiceApplication {

  public static void main(String[] args) {
    if (args.length > 0 && "--healthcheck".equals(args[0])) {
      System.exit(runHealthCheck());
    }
    SpringApplication.run(ComplaintsServiceApplication.class, args);
  }

  private static int runHealthCheck() {
    try (HttpClient client =
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()) {
      HttpRequest request =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:8080/actuator/health/readiness"))
              .timeout(Duration.ofSeconds(3))
              .GET()
              .build();
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      return response.statusCode() == 200 ? 0 : 1;
    } catch (Exception ex) {
      return 1;
    }
  }
}
