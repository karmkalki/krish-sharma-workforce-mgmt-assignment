package com.railse.hiring.workforcemgmt.model;

import lombok.Data;
/*task 3*/
@Data
public class TaskComment {
    private String commenter;
    private String message;
    private long timestamp;
}
