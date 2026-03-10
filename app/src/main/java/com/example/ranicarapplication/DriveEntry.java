package com.example.ranicarapplication;

public class DriveEntry {
    private final long   id;
    private final long   carId;
    private final String date;
    private final double distance;
    private final String passengerName;
    private final double gasUsed;
    private final long   durationSeconds;
    private final String notes;
    private final String startAddress;
    private final String endAddress;
    private final String routeImagePath;
    private final double income;
    private final double tip;
    private final String waypointsJson;

    public DriveEntry(long id, long carId, String date, double distance,
                      String passengerName, double gasUsed, long durationSeconds,
                      String notes, String startAddress, String endAddress,
                      String routeImagePath, double income, double tip, String waypointsJson) {
        this.id              = id;
        this.carId           = carId;
        this.date            = date;
        this.distance        = distance;
        this.passengerName   = passengerName;
        this.gasUsed         = gasUsed;
        this.durationSeconds = durationSeconds;
        this.notes           = notes;
        this.startAddress    = startAddress;
        this.endAddress      = endAddress;
        this.routeImagePath  = routeImagePath;
        this.income          = income;
        this.tip             = tip;
        this.waypointsJson   = waypointsJson;
    }

    public long   getId()              { return id; }
    public long   getCarId()           { return carId; }
    public String getDate()            { return date; }
    public double getDistance()        { return distance; }
    public String getPassengerName()   { return passengerName; }
    public double getGasUsed()         { return gasUsed; }
    public long   getDurationSeconds() { return durationSeconds; }
    public String getNotes()           { return notes; }
    public String getStartAddress()    { return startAddress; }
    public String getEndAddress()      { return endAddress; }
    public String getRouteImagePath()  { return routeImagePath; }
    public double getIncome()          { return income; }
    public double getTip()             { return tip; }
    public String getWaypointsJson()   { return waypointsJson; }
}
