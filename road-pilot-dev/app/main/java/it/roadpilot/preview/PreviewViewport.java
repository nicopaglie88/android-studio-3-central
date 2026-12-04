package it.roadpilot.preview;

import java.util.ArrayList;
import java.util.List;

/** Uniform, local preview projection. Not a basemap or guidance renderer. */
public final class PreviewViewport {
    public record Pixel(double x, double y) {}
    private PreviewViewport() {}
    public static List<Pixel> fit(List<PreviewGate.Point> path, double left, double top,
                                  double right, double bottom, double padding) {
        if (path == null || path.size() < 2 || path.size() > 40000 ||
                !Double.isFinite(left) || !Double.isFinite(top) || !Double.isFinite(right) ||
                !Double.isFinite(bottom) || !Double.isFinite(padding) || padding < 0 ||
                right-left<=2*padding || bottom-top<=2*padding) return List.of();
        double minLat=90, maxLat=-90, minLon=180, maxLon=-180;
        for(var p:path){
            if(PreviewGate.segment(p)==null) return List.of();
            minLat=Math.min(minLat,p.lat());maxLat=Math.max(maxLat,p.lat());
            minLon=Math.min(minLon,p.lon());maxLon=Math.max(maxLon,p.lon());
        }
        // Avoid drawing a world-spanning line or projecting navigation use cases
        // unsupported by a local preview projection.
        if (maxLat-minLat>2 || maxLon-minLon>3) return List.of();
        double ratio=Math.cos(Math.toRadians((minLat+maxLat)/2));
        double w=(maxLon-minLon)*ratio,h=maxLat-minLat;
        if(w==0 && h==0)return List.of();
        double scale=Math.min(w==0?Double.POSITIVE_INFINITY:(right-left-2*padding)/w,
            h==0?Double.POSITIVE_INFINITY:(bottom-top-2*padding)/h);
        if (!Double.isFinite(scale)) return List.of();
        double offsetX=(left+right-w*scale)/2,offsetY=(top+bottom-h*scale)/2;
        var out = new ArrayList<Pixel>(path.size());
        for(var p:path)out.add(new Pixel(offsetX + (p.lon()-minLon)*ratio*scale,
             offsetY + (maxLat-p.lat())*scale));
        return List.copyOf(out);
    }
}
