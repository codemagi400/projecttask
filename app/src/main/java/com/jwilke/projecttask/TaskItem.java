/*
 * File: app/src/main/java/com/jwilke/projecttask/TaskItem.java
 * Date: 2026-11-30 00:54 EST
 * Author: Jeffrey A. Wilke
 * Package: com.jwilke.projecttask
 * Description: Data model representing a joined task record with project and development stage metadata.
 */
package com.jwilke.projecttask;

public class TaskItem {
    public long id;
    public long projectId;
    public String projectName;
    public long stageId;
    public String stageName;
    public boolean isClosed;
    public String description;
    public String createdAt;
    public String updatedAt;

    public TaskItem(long id,
                    long projectId,
                    String projectName,
                    long stageId,
                    String stageName,
                    boolean isClosed,
                    String description,
                    String createdAt,
                    String updatedAt) {
        this.id = id;
        this.projectId = projectId;
        this.projectName = projectName;
        this.stageId = stageId;
        this.stageName = stageName;
        this.isClosed = isClosed;
        this.description = description;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
