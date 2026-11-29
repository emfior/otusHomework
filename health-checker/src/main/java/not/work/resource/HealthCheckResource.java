package not.work.resource;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.InternalServerErrorException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import not.work.model.HealthResponse;

@Path("/health/")
public class HealthCheckResource {


  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public HealthResponse health(@QueryParam("fail") boolean fail, @QueryParam("delayMs") long delayMs)
      throws InterruptedException {
    if (delayMs > 0) {
      Thread.sleep(Math.min(delayMs, 1000));
    }
    if (fail) {
      throw new InternalServerErrorException();
    }
    return new HealthResponse("OK");
  }
}
