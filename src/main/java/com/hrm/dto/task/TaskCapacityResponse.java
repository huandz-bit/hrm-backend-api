package com.hrm.dto.task;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskCapacityResponse {
    private Long assigneeId;
    private int highTasks;
    private int mediumTasks;
    private int lowTasks;
    private int totalOpenTasks;
    private int currentLoadUnits;
    private int addedLoadUnits;
    private int capacityUnits;
    private boolean exceedsCapacity;
    private String message;
}
