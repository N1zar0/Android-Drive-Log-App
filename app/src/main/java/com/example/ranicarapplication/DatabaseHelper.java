package com.example.ranicarapplication;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME    = "drives.db";
    private static final int    DB_VERSION = 5;

    // ── Cars table ──────────────────────────────────────────────────────────
    private static final String TABLE_CARS      = "cars";
    private static final String COL_CAR_PK      = "id";
    private static final String COL_CAR_NAME    = "name";
    private static final String COL_CAR_MAKE    = "make";
    private static final String COL_CAR_MODEL   = "car_model";
    private static final String COL_CAR_YEAR    = "year";

    // ── Drives table ────────────────────────────────────────────────────────
    private static final String TABLE_DRIVES        = "drives";
    private static final String COL_ID              = "id";
    private static final String COL_CAR_ID          = "car_id";
    private static final String COL_DATE            = "date";
    private static final String COL_DISTANCE        = "distance";
    private static final String COL_PASSENGER_NAME  = "passenger_name";
    private static final String COL_GAS             = "gas_used";
    private static final String COL_DURATION        = "duration_seconds";
    private static final String COL_NOTES           = "notes";
    private static final String COL_START_ADDR      = "start_address";
    private static final String COL_END_ADDR        = "end_address";
    private static final String COL_ROUTE_IMG       = "route_image_path";
    private static final String COL_INCOME          = "income";
    private static final String COL_TIP             = "tip";
    private static final String COL_WAYPOINTS_JSON  = "waypoints_json";

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_CARS + " (" +
                COL_CAR_PK    + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_CAR_NAME  + " TEXT NOT NULL, " +
                COL_CAR_MAKE  + " TEXT, " +
                COL_CAR_MODEL + " TEXT, " +
                COL_CAR_YEAR  + " TEXT)");

        db.execSQL("CREATE TABLE " + TABLE_DRIVES + " (" +
                COL_ID              + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_CAR_ID          + " INTEGER NOT NULL DEFAULT 0, " +
                COL_DATE            + " TEXT NOT NULL, " +
                COL_DISTANCE        + " REAL NOT NULL, " +
                COL_PASSENGER_NAME  + " TEXT, " +
                COL_GAS             + " REAL NOT NULL, " +
                COL_DURATION        + " INTEGER NOT NULL DEFAULT 0, " +
                COL_NOTES           + " TEXT, " +
                COL_START_ADDR      + " TEXT, " +
                COL_END_ADDR        + " TEXT, " +
                COL_ROUTE_IMG       + " TEXT, " +
                COL_INCOME          + " REAL NOT NULL DEFAULT 0, " +
                COL_TIP             + " REAL NOT NULL DEFAULT 0, " +
                COL_WAYPOINTS_JSON  + " TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE drives ADD COLUMN car_id INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE drives ADD COLUMN start_address TEXT");
            db.execSQL("ALTER TABLE drives ADD COLUMN end_address TEXT");
            db.execSQL("ALTER TABLE drives ADD COLUMN route_image_path TEXT");

            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CARS + " (" +
                    COL_CAR_PK    + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COL_CAR_NAME  + " TEXT NOT NULL, " +
                    COL_CAR_MAKE  + " TEXT, " +
                    COL_CAR_MODEL + " TEXT, " +
                    COL_CAR_YEAR  + " TEXT)");
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE " + TABLE_DRIVES + " ADD COLUMN " + COL_INCOME + " REAL NOT NULL DEFAULT 0");
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE " + TABLE_DRIVES + " ADD COLUMN " + COL_TIP + " REAL NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE_DRIVES + " ADD COLUMN " + COL_WAYPOINTS_JSON + " TEXT");
        }
    }

    // ── Cars CRUD ────────────────────────────────────────────────────────────

    public long insertCar(String name, String make, String model, String year) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_CAR_NAME,  name);
        cv.put(COL_CAR_MAKE,  make);
        cv.put(COL_CAR_MODEL, model);
        cv.put(COL_CAR_YEAR,  year);
        long id = db.insert(TABLE_CARS, null, cv);
        db.close();
        return id;
    }

    public List<Car> getAllCars() {
        List<Car> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_CARS, null, null, null, null, null, COL_CAR_PK + " ASC");
        if (c.moveToFirst()) {
            do { list.add(carFromCursor(c)); } while (c.moveToNext());
        }
        c.close();
        db.close();
        return list;
    }

    public Car getCar(long id) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_CARS, null, COL_CAR_PK + "=?",
                new String[]{String.valueOf(id)}, null, null, null);
        Car car = null;
        if (c.moveToFirst()) car = carFromCursor(c);
        c.close();
        db.close();
        return car;
    }

    /** Deletes the car and every drive logged under it. */
    public void deleteCar(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_DRIVES, COL_CAR_ID + "=?", new String[]{String.valueOf(id)});
        db.delete(TABLE_CARS,   COL_CAR_PK  + "=?", new String[]{String.valueOf(id)});
        db.close();
    }

    public int getDriveCountForCar(long carId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_DRIVES +
                " WHERE " + COL_CAR_ID + "=?", new String[]{String.valueOf(carId)});
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        db.close();
        return count;
    }

    // ── Drives CRUD ──────────────────────────────────────────────────────────

    public long insertDrive(long carId, String date, double distance, String passengerName,
                            double gas, long durationSeconds, String notes,
                            String startAddress, String endAddress,
                            double income, double tip, String waypointsJson) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_CAR_ID,          carId);
        cv.put(COL_DATE,            date);
        cv.put(COL_DISTANCE,        distance);
        cv.put(COL_PASSENGER_NAME,  passengerName);
        cv.put(COL_GAS,             gas);
        cv.put(COL_DURATION,        durationSeconds);
        cv.put(COL_NOTES,           notes);
        cv.put(COL_START_ADDR,      startAddress);
        cv.put(COL_END_ADDR,        endAddress);
        cv.put(COL_INCOME,          income);
        cv.put(COL_TIP,             tip);
        cv.put(COL_WAYPOINTS_JSON,  waypointsJson);
        long id = db.insert(TABLE_DRIVES, null, cv);
        db.close();
        return id;
    }

    public void updateDrive(long driveId, String date, double distance,
                            String passengerName, double gas,
                            long durationSeconds, String notes,
                            double income, double tip,
                            String startAddress, String endAddress) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_DATE,            date);
        cv.put(COL_DISTANCE,        distance);
        cv.put(COL_PASSENGER_NAME,  passengerName);
        cv.put(COL_GAS,             gas);
        cv.put(COL_DURATION,        durationSeconds);
        cv.put(COL_NOTES,           notes);
        cv.put(COL_INCOME,          income);
        cv.put(COL_TIP,             tip);
        cv.put(COL_START_ADDR,      startAddress);
        cv.put(COL_END_ADDR,        endAddress);
        db.update(TABLE_DRIVES, cv, COL_ID + "=?", new String[]{String.valueOf(driveId)});
        db.close();
    }

    public void updateDriveRoutePath(long driveId, String routeImagePath) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_ROUTE_IMG, routeImagePath);
        db.update(TABLE_DRIVES, cv, COL_ID + "=?", new String[]{String.valueOf(driveId)});
        db.close();
    }

    public List<DriveEntry> getDrivesByCarId(long carId) {
        List<DriveEntry> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        // Sort by date chronologically newest-first: reformat dd/MM/yyyy HH:mm → yyyyMMdd HH:mm
        String orderBy = "substr(date,7,4)||substr(date,4,2)||substr(date,1,2)||substr(date,12) DESC";
        Cursor c = db.query(TABLE_DRIVES, null, COL_CAR_ID + "=?",
                new String[]{String.valueOf(carId)}, null, null, orderBy);
        if (c.moveToFirst()) {
            do { list.add(driveFromCursor(c)); } while (c.moveToNext());
        }
        c.close();
        db.close();
        return list;
    }

    public void deleteDrive(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_DRIVES, COL_ID + "=?", new String[]{String.valueOf(id)});
        db.close();
    }

    /** Deletes every drive logged under the given passenger name for a car. */
    public int deleteDrivesByPassenger(long carId, String passengerName) {
        SQLiteDatabase db = getWritableDatabase();
        int count = db.delete(TABLE_DRIVES,
                COL_CAR_ID + "=? AND " + COL_PASSENGER_NAME + "=?",
                new String[]{String.valueOf(carId), passengerName});
        db.close();
        return count;
    }

    public int getDriveCountForPassenger(long carId, String passengerName) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_DRIVES +
                " WHERE " + COL_CAR_ID + "=? AND " + COL_PASSENGER_NAME + "=?",
                new String[]{String.valueOf(carId), passengerName});
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        db.close();
        return count;
    }

    // ── Passenger queries ────────────────────────────────────────────────────

    public List<String> getUniquePassengers(long carId) {
        List<String> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT DISTINCT " + COL_PASSENGER_NAME +
                " FROM " + TABLE_DRIVES +
                " WHERE " + COL_CAR_ID + "=?" +
                " AND " + COL_PASSENGER_NAME + " IS NOT NULL" +
                " AND " + COL_PASSENGER_NAME + " != ''" +
                " ORDER BY " + COL_PASSENGER_NAME + " ASC",
                new String[]{String.valueOf(carId)});
        if (c.moveToFirst()) {
            do { list.add(c.getString(0)); } while (c.moveToNext());
        }
        c.close();
        db.close();
        return list;
    }

    public List<DriveEntry> getDrivesByPassenger(long carId, String passengerName) {
        List<DriveEntry> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE_DRIVES, null,
                COL_CAR_ID + "=? AND " + COL_PASSENGER_NAME + "=?",
                new String[]{String.valueOf(carId), passengerName},
                null, null, COL_ID + " DESC");
        if (c.moveToFirst()) {
            do { list.add(driveFromCursor(c)); } while (c.moveToNext());
        }
        c.close();
        db.close();
        return list;
    }

    // ── Address autocomplete ─────────────────────────────────────────────────

    /** Returns unique non-null/non-empty addresses (start + end combined) for a car, alphabetically sorted. */
    public List<String> getAllAddresses(long carId) {
        List<String> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String carIdStr = String.valueOf(carId);
        Cursor c = db.rawQuery(
                "SELECT DISTINCT addr FROM (" +
                "  SELECT " + COL_START_ADDR + " AS addr FROM " + TABLE_DRIVES +
                "  WHERE " + COL_CAR_ID + "=? AND " + COL_START_ADDR + " IS NOT NULL AND " + COL_START_ADDR + " != ''" +
                "  UNION" +
                "  SELECT " + COL_END_ADDR + " AS addr FROM " + TABLE_DRIVES +
                "  WHERE " + COL_CAR_ID + "=? AND " + COL_END_ADDR + " IS NOT NULL AND " + COL_END_ADDR + " != ''" +
                ") ORDER BY addr ASC",
                new String[]{carIdStr, carIdStr});
        if (c.moveToFirst()) {
            do { list.add(c.getString(0)); } while (c.moveToNext());
        }
        c.close();
        db.close();
        return list;
    }

    // ── Stats ────────────────────────────────────────────────────────────────

    /**
     * Returns [totalDrives, totalDistance, totalGas, totalDurationSeconds, totalIncome, totalTips]
     * for the given car.
     */
    public double[] getSummaryStats(long carId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COUNT(*), SUM(" + COL_DISTANCE + "), SUM(" + COL_GAS + "), " +
                "SUM(" + COL_DURATION + "), SUM(" + COL_INCOME + "), SUM(" + COL_TIP + ")" +
                " FROM " + TABLE_DRIVES + " WHERE " + COL_CAR_ID + "=?",
                new String[]{String.valueOf(carId)});
        double[] stats = new double[6];
        if (c.moveToFirst()) {
            for (int i = 0; i < 6; i++) stats[i] = c.getDouble(i);
        }
        c.close();
        db.close();
        return stats;
    }

    /**
     * Returns [trips, totalDistance, totalGas, totalDurationSeconds, totalIncome, totalTips]
     * for the given passenger and car.
     */
    public double[] getPassengerStats(long carId, String passengerName) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COUNT(*), SUM(" + COL_DISTANCE + "), SUM(" + COL_GAS + "), " +
                "SUM(" + COL_DURATION + "), SUM(" + COL_INCOME + "), SUM(" + COL_TIP + ")" +
                " FROM " + TABLE_DRIVES +
                " WHERE " + COL_CAR_ID + "=? AND " + COL_PASSENGER_NAME + "=?",
                new String[]{String.valueOf(carId), passengerName});
        double[] stats = new double[6];
        if (c.moveToFirst()) {
            for (int i = 0; i < 6; i++) stats[i] = c.getDouble(i);
        }
        c.close();
        db.close();
        return stats;
    }

    /** Returns the sum of income for all drives with the given passenger for a car. */
    public double getTotalIncomeByPassenger(long carId, String passengerName) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT SUM(" + COL_INCOME + ") FROM " + TABLE_DRIVES +
                " WHERE " + COL_CAR_ID + "=? AND " + COL_PASSENGER_NAME + "=?",
                new String[]{String.valueOf(carId), passengerName});
        double total = 0;
        if (c.moveToFirst()) total = c.getDouble(0);
        c.close();
        db.close();
        return total;
    }

    // ── Monthly stats ─────────────────────────────────────────────────────────

    public static class MonthStat {
        public final String monthLabel;   // e.g. "March 2026"
        public final int    drives;
        public final double distance, gas, income, tips;
        public final long   durationSeconds;

        MonthStat(String monthLabel, int drives, double distance, double gas,
                  long durationSeconds, double income, double tips) {
            this.monthLabel      = monthLabel;
            this.drives          = drives;
            this.distance        = distance;
            this.gas             = gas;
            this.durationSeconds = durationSeconds;
            this.income          = income;
            this.tips            = tips;
        }
    }

    /** Returns one MonthStat per month (newest first) for the given car. */
    public List<MonthStat> getMonthlySummary(long carId) {
        List<MonthStat> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        // date format: "dd/MM/yyyy HH:mm"
        // Group key = "MM/yyyy"; sort descending by "yyyy||MM"
        String sql =
            "SELECT substr(date,4,2)||'/'||substr(date,7,4) AS month_key," +
            " COUNT(*)," +
            " SUM(" + COL_DISTANCE + ")," +
            " SUM(" + COL_GAS + ")," +
            " SUM(" + COL_DURATION + ")," +
            " SUM(" + COL_INCOME + ")," +
            " SUM(" + COL_TIP + ")" +
            " FROM " + TABLE_DRIVES +
            " WHERE " + COL_CAR_ID + "=?" +
            " GROUP BY month_key" +
            " ORDER BY substr(date,7,4)||substr(date,4,2) DESC";
        Cursor c = db.rawQuery(sql, new String[]{String.valueOf(carId)});
        if (c.moveToFirst()) {
            String[] monthNames = {"January","February","March","April","May","June",
                                   "July","August","September","October","November","December"};
            do {
                String key = c.getString(0); // "MM/yyyy"
                String label;
                try {
                    int mm   = Integer.parseInt(key.substring(0, 2));
                    String yyyy = key.substring(3);
                    label = monthNames[mm - 1] + " " + yyyy;
                } catch (Exception e) {
                    label = key;
                }
                list.add(new MonthStat(label, c.getInt(1), c.getDouble(2),
                        c.getDouble(3), c.getLong(4), c.getDouble(5), c.getDouble(6)));
            } while (c.moveToNext());
        }
        c.close();
        db.close();
        return list;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Car carFromCursor(Cursor c) {
        return new Car(
                c.getLong(c.getColumnIndexOrThrow(COL_CAR_PK)),
                c.getString(c.getColumnIndexOrThrow(COL_CAR_NAME)),
                c.getString(c.getColumnIndexOrThrow(COL_CAR_MAKE)),
                c.getString(c.getColumnIndexOrThrow(COL_CAR_MODEL)),
                c.getString(c.getColumnIndexOrThrow(COL_CAR_YEAR)));
    }

    private DriveEntry driveFromCursor(Cursor c) {
        int tipIdx = c.getColumnIndex(COL_TIP);
        int wptIdx = c.getColumnIndex(COL_WAYPOINTS_JSON);
        double tip = (tipIdx >= 0) ? c.getDouble(tipIdx) : 0;
        String waypointsJson = (wptIdx >= 0) ? c.getString(wptIdx) : null;

        return new DriveEntry(
                c.getLong(c.getColumnIndexOrThrow(COL_ID)),
                c.getLong(c.getColumnIndexOrThrow(COL_CAR_ID)),
                c.getString(c.getColumnIndexOrThrow(COL_DATE)),
                c.getDouble(c.getColumnIndexOrThrow(COL_DISTANCE)),
                c.getString(c.getColumnIndexOrThrow(COL_PASSENGER_NAME)),
                c.getDouble(c.getColumnIndexOrThrow(COL_GAS)),
                c.getLong(c.getColumnIndexOrThrow(COL_DURATION)),
                c.getString(c.getColumnIndexOrThrow(COL_NOTES)),
                c.getString(c.getColumnIndexOrThrow(COL_START_ADDR)),
                c.getString(c.getColumnIndexOrThrow(COL_END_ADDR)),
                c.getString(c.getColumnIndexOrThrow(COL_ROUTE_IMG)),
                c.getDouble(c.getColumnIndexOrThrow(COL_INCOME)),
                tip,
                waypointsJson);
    }
}
