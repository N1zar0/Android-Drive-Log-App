package com.example.ranicarapplication;

public class Car {
    private final long   id;
    private final String name;
    private final String make;
    private final String model;
    private final String year;

    public Car(long id, String name, String make, String model, String year) {
        this.id    = id;
        this.name  = name;
        this.make  = make;
        this.model = model;
        this.year  = year;
    }

    public long   getId()    { return id; }
    public String getName()  { return name; }
    public String getMake()  { return make; }
    public String getModel() { return model; }
    public String getYear()  { return year; }

    /** "Name (Make Model)" or just "Name" when make/model are absent. */
    public String getDisplayName() {
        if ((make == null || make.isEmpty()) && (model == null || model.isEmpty())) {
            return name;
        }
        StringBuilder sb = new StringBuilder(name).append(" (");
        if (make  != null && !make.isEmpty())  sb.append(make).append(" ");
        if (model != null && !model.isEmpty()) sb.append(model);
        return sb.toString().trim() + ")";
    }
}
