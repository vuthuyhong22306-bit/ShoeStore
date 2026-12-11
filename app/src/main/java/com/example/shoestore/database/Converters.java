package com.example.shoestore.database;

import androidx.room.TypeConverter;

import com.example.shoestore.model.ProductVariant;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;

public class Converters {
    private static final Gson gson = new Gson();

    @TypeConverter
    public static String fromMap(Map<String, Boolean> map) {
        if (map == null) {
            return null;
        }
        return gson.toJson(map);
    }

    @TypeConverter
    public static Map<String, Boolean> toMap(String value) {
        if (value == null) {
            return new HashMap<>();
        }
        Type mapType = new TypeToken<Map<String, Boolean>>() {}.getType();
        Map<String, Boolean> map = gson.fromJson(value, mapType);
        return map != null ? map : new HashMap<>();
    }

    @TypeConverter
    public static String fromVariantMap(Map<String, ProductVariant> map) {
        if (map == null) {
            return null;
        }
        return gson.toJson(map);
    }

    @TypeConverter
    public static Map<String, ProductVariant> toVariantMap(String value) {
        if (value == null) {
            return new HashMap<>();
        }
        Type mapType = new TypeToken<Map<String, ProductVariant>>() {}.getType();
        Map<String, ProductVariant> map = gson.fromJson(value, mapType);
        return map != null ? map : new HashMap<>();
    }
}
