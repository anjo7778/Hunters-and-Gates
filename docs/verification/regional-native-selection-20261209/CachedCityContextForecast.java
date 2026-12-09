import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import me.daddychurchill.CityWorld.compat.noise.SimplexNoiseGenerator;
import me.daddychurchill.CityWorld.Support.Odds;

/** Read-only context forecast for already accepted original site records.
 * The only native methods executed are pure SimplexNoiseGenerator/Odds.
 * No CitySites, generator, lot API, server, terrain or world is constructed.
 * Thresholds are transcribed from the pinned ShapeProvider_Vanilla bytecode;
 * original default includeMunicipalities/includeIndustrialSectors/includeFarms
 * flags are assumed true and retained as explicit forecast assumptions.
 */
public final class CachedCityContextForecast {
    public static void main(String[] args) throws Exception {
        var noise = new SimplexNoiseGenerator(9L + 2L);
        System.out.println("rank\tcityX\tcityZ\tmapX\tmapZ\tdx\tdz\tratio\tdraw\tcontext");
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            if (line.isBlank()) continue;
            var fields = line.split("\\t");
            int rank = Integer.parseInt(fields[0]), x = Integer.parseInt(fields[1]);
            int z = Integer.parseInt(fields[2]), radius = Integer.parseInt(fields[3]);
            for (int ox = Math.floorDiv(x - 512,160)*10; ox <= Math.floorDiv(x + 512,160)*10; ox += 10) {
                for (int oz = Math.floorDiv(z - 512,160)*10; oz <= Math.floorDiv(z + 512,160)*10; oz += 10) {
                    double dx = (ox+5)*16-x, dz = (oz+5)*16-z;
                    double ratio = Math.sqrt(dx*dx+dz*dz)/radius;
                    long seed = (long)(noise.noise(ox*0.0026041666666666665d,
                            oz*0.0026041666666666665d,0)*9.223372036854776E18d);
                    double draw = new Odds(seed).getRandomDouble();
                    String context;
                    if ((Math.abs(dx)<=80 && Math.abs(dz)<=80) || ratio<.35)
                        context = draw<.125 ? "PARK" : "HIGHRISE";
                    else if (ratio<.8)
                        context = draw<.35 ? "MIDRISE" : draw<.5 ? "MUNICIPAL" : draw<.62 ? "CONSTRUCTION"
                                : draw<.78 ? "INDUSTRIAL" : "LOWRISE";
                    else if (ratio<1.15)
                        context = draw<.55 ? "NEIGHBORHOOD" : draw<.8 ? "FARM" : "LOWRISE";
                    else context = "FARM";
                    System.out.printf(Locale.ROOT,"%d\t%d\t%d\t%d\t%d\t%.1f\t%.1f\t%.12f\t%.17g\t%s%n",
                            rank,x,z,ox,oz,dx,dz,ratio,draw,context);
                }
            }
        }
    }
}
