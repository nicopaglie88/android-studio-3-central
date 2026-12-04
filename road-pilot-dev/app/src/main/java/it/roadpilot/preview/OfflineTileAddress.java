package it.roadpilot.preview;

/** XYZ viewport tile address to MBTiles 1.3 stored row. */
public record OfflineTileAddress(int zoom, int column, int storedRow) {
    public static final String QUERY = "SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? AND length(tile_data) BETWEEN 1 AND 524288 LIMIT 2";
    public static OfflineTileAddress xyz(int z, int x, int y) {
        if(z<0 || z>20) return null;
        int n=1<<z;
        if(x<0 || y<0 || x>=n || y>=n) return null;
        return new OfflineTileAddress(z,x,n-1-y);
    }
    public String[] arguments() {
        return new String[]{Integer.toString(zoom),Integer.toString(column),Integer.toString(storedRow)};
    }
}
