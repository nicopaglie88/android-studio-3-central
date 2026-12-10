package it.roadpilot.preview;

import java.util.ArrayList;
import java.util.List;

/** Single Web Mercator camera for the offline raster map and route overlay.
 *  Uses 256 logical pixels per slippy tile; 512px source images use the same bounds. */
public final class OfflineMapCamera {
    public record Point(double x, double y) {}
    public record Tile(int zoom, int x, int y, double left, double top, double right, double bottom) {}
    private record World(double x, double y) {}
    private record Rect(double l, double t, double r, double b) {}
    private static final double MAX_LAT=85.05112878;
    private static final int MAX_TILES=32;
    private static final int TILE=256;
    private final Rect rect;
    private final int zoom;
    private final double originX,originY,scale;

    private OfflineMapCamera(Rect r,int z,double x,double y,double scale) {
        this.rect=r;this.zoom=z;this.originX=x;this.originY=y;this.scale=scale;
    }

    /** Returns null when the available zoom/viewport cannot safely fit this local route. */
    public static OfflineMapCamera fit(List<PreviewGate.Point> route,double left,double top,double right,
                                       double bottom,double pad,int minZoom,int maxZoom) {
        if (route==null || route.size()<2 || route.size()>40000 || minZoom<0 ||
            minZoom>maxZoom || maxZoom>20 || !Double.isFinite(left) || !Double.isFinite(top) ||
            !Double.isFinite(right) || !Double.isFinite(bottom) || !Double.isFinite(pad) ||
            pad<0 || right-left<=2*pad || bottom-top<=2*pad ||
            right-left>4096 || bottom-top>4096) return null;
        double minX=1,maxX=0,minY=1,maxY=0;
        for(var p:route) {
            var w=world(p);
            if(w==null)return null;
            minX=Math.min(minX,w.x());maxX=Math.max(maxX,w.x());minY=Math.min(minY,w.y());maxY=Math.max(maxY,w.y());
        }
        // Do not guess antimeridian/worldwide traversals on this local-preview interface.
        double width=maxX-minX,height=maxY-minY;
        if(width>0.02 || height>0.02 || width==0&&height==0) return null;
        double cap=Math.min(width==0?Double.POSITIVE_INFINITY:(right-left-2*pad)/width,
            height==0?Double.POSITIVE_INFINITY:(bottom-top-2*pad)/height);
        // Keep a center-aligned camera with identical horizontal/vertical scale.
        for(int z=maxZoom;z>=minZoom;z--) {
            int worldSize=TILE*(1<<z);
            double rescale=Math.min((double)worldSize,cap)/worldSize;
            if(rescale<0.5) continue;
            var camera=new OfflineMapCamera(new Rect(left,top,right,bottom),z,
                (minX+maxX)*worldSize/2-(right-left)/(2*rescale),
                (minY+maxY)*worldSize/2-(bottom-top)/(2*rescale),rescale);
            if(!camera.tiles().isEmpty())return camera;
        }
        return null;
    }

    public Point point(PreviewGate.Point coordinate) {
        var w=world(coordinate);
        if(w==null)return null;
        int n=TILE*(1<<zoom);
        return new Point(rect.l() + (w.x()*n-originX)*scale,rect.t() + (w.y()*n-originY)*scale);
    }

    /** Returns exact on-screen rectangles aligned with point(). No network access. */
    public List<Tile> tiles() {
        int n=1<<zoom;
        int x0=Math.max(0,(int)Math.floor(originX/TILE));
        int y0=Math.max(0,(int)Math.floor(originY/TILE));
        int x1=Math.min(n-1,(int)Math.ceil((originX+(rect.r()-rect.l())/scale)/TILE)-1);
        int y1=Math.min(n-1,(int)Math.ceil((originY+(rect.b()-rect.t())/scale)/TILE)-1);
        if(x1<x0||y1<y0||(long)(x1-x0+1)*(y1-y0+1)>MAX_TILES)return List.of();
        var out=new ArrayList<Tile>();
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++) {
            double l=rect.l()+(x*TILE-originX)*scale,t=rect.t()+(y*TILE-originY)*scale;
            out.add(new Tile(zoom,x,y,l,t,l+TILE*scale,t+TILE*scale));
        }
        return List.copyOf(out);
    }

    private static World world(PreviewGate.Point p) {
        if(p==null||!Double.isFinite(p.lat())||!Double.isFinite(p.lon())||
            Math.abs(p.lat())>MAX_LAT||p.lon() < -180 || p.lon()>=180)return null;
        double sin=Math.sin(Math.toRadians(p.lat()));
        return new World((p.lon()+180.0)/360,(1-Math.log((1+sin)/(1-sin))/(2*Math.PI))/2);
    }
}
