package com.railse.hiring.workforcemgmt.model;

import lombok.Data;

@Data
public class TaskActivityLog {
    private String event;
    private long timestamp;
}
