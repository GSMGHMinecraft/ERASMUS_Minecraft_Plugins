package de.gsmgh.rewardsystem;

//data class for saving coordinates
public class Coordinate {
    int x;
    int y;
    int z;
    public Coordinate(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }
}
