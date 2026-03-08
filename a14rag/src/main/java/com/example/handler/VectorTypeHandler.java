package com.example.handler;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;
import org.apache.ibatis.type.MappedTypes;
//import org.postgresql.util.PGobject;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;

//@MappedTypes(float[].class)
//@MappedJdbcTypes(JdbcType.OTHER)
//public class VectorTypeHandler extends BaseTypeHandler<float[]> {
//
//    @Override
//    public void setNonNullParameter(PreparedStatement ps, int i, float[] parameter, JdbcType jdbcType) throws SQLException {
//        PGobject pgObject = new PGobject();
//        pgObject.setType("vector");
//        // 将float数组转换为PostgreSQL vector格式: [1.2,3.4,5.6]
//        pgObject.setValue(Arrays.toString(parameter)
//                .replace("[", "")
//                .replace("]", "")
//                .replace(" ", ""));
//        ps.setObject(i, pgObject);
//    }
//
//    @Override
//    public float[] getNullableResult(ResultSet rs, String columnName) throws SQLException {
//        return parseVector(rs.getString(columnName));
//    }
//
//    @Override
//    public float[] getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
//        return parseVector(rs.getString(columnIndex));
//    }
//
//    @Override
//    public float[] getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
//        return parseVector(cs.getString(columnIndex));
//    }
//
//    private float[] parseVector(String vectorStr) {
//        if (vectorStr == null || vectorStr.isEmpty()) return new float[0];
//
//        // 处理不同格式的vector字符串
//        vectorStr = vectorStr.trim();
//        if (vectorStr.startsWith("[") && vectorStr.endsWith("]")) {
//            vectorStr = vectorStr.substring(1, vectorStr.length() - 1);
//        }
//
//        String[] parts = vectorStr.split(",");
//        float[] result = new float[parts.length];
//
//        for (int i = 0; i < parts.length; i++) {
//            result[i] = Float.parseFloat(parts[i].trim());
//        }
//        return result;
//    }
//}