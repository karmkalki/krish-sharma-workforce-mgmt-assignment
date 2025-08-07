

package com.railse.hiring.workforcemgmt.service;


import com.railse.hiring.workforcemgmt.common.exception.ResourceNotFoundException;
import com.railse.hiring.workforcemgmt.dto.*;
import com.railse.hiring.workforcemgmt.mapper.ITaskManagementMapper;
import com.railse.hiring.workforcemgmt.model.TaskActivityLog;
import com.railse.hiring.workforcemgmt.model.TaskComment;
import com.railse.hiring.workforcemgmt.model.TaskManagement;
import com.railse.hiring.workforcemgmt.model.enums.Priority;
import com.railse.hiring.workforcemgmt.model.enums.Task;
import com.railse.hiring.workforcemgmt.model.enums.TaskStatus;
import com.railse.hiring.workforcemgmt.repository.TaskRepository;
import com.railse.hiring.workforcemgmt.service.TaskManagementService;
import org.springframework.stereotype.Service;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;


@Service
public class TaskManagementServiceImpl implements TaskManagementService {


   private final TaskRepository taskRepository;
   private final ITaskManagementMapper taskMapper;


   public TaskManagementServiceImpl(TaskRepository taskRepository, ITaskManagementMapper taskMapper) {
       this.taskRepository = taskRepository;
       this.taskMapper = taskMapper;
   }


   @Override
   public TaskManagementDto findTaskById(Long id) {
       TaskManagement task = taskRepository.findById(id)
               .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
       /*task 3*/
       task.getComments().sort(Comparator.comparing(TaskComment::getTimestamp));
       task.getActivityHistory().sort(Comparator.comparing(TaskActivityLog::getTimestamp));

       return taskMapper.modelToDto(task);
   }


   @Override
   public List<TaskManagementDto> createTasks(TaskCreateRequest createRequest) {
       List<TaskManagement> createdTasks = new ArrayList<>();
       for (TaskCreateRequest.RequestItem item : createRequest.getRequests()) {
           TaskManagement newTask = new TaskManagement();
           newTask.setReferenceId(item.getReferenceId());
           newTask.setReferenceType(item.getReferenceType());
           newTask.setTask(item.getTask());
           newTask.setAssigneeId(item.getAssigneeId());
           newTask.setPriority(item.getPriority());
           newTask.setTaskDeadlineTime(item.getTaskDeadlineTime());
           newTask.setStatus(TaskStatus.ASSIGNED);
           newTask.setDescription("New task created.");
           createdTasks.add(taskRepository.save(newTask));
       }
       return taskMapper.modelListToDtoList(createdTasks);
   }


   @Override
   public List<TaskManagementDto> updateTasks(UpdateTaskRequest updateRequest) {
       List<TaskManagement> updatedTasks = new ArrayList<>();
       for (UpdateTaskRequest.RequestItem item : updateRequest.getRequests()) {
           TaskManagement task = taskRepository.findById(item.getTaskId())
                   .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + item.getTaskId()));


           if (item.getTaskStatus() != null) {
               task.setStatus(item.getTaskStatus());
           }
           if (item.getDescription() != null) {
               task.setDescription(item.getDescription());
           }
           updatedTasks.add(taskRepository.save(task));
       }
       return taskMapper.modelListToDtoList(updatedTasks);
   }
   
   /*my logic method fix 1 bug of code */
   @Override
   public String assignByReference(AssignByReferenceRequest request) {
       List<Task> applicableTasks = Task.getTasksByReferenceType(request.getReferenceType());
       List<TaskManagement> existingTasks = taskRepository.findByReferenceIdAndReferenceType(
               request.getReferenceId(), request.getReferenceType());

       for (Task taskType : applicableTasks) {
           List<TaskManagement> tasksOfType = existingTasks.stream()
                   .filter(t -> t.getTask() == taskType && t.getStatus() != TaskStatus.COMPLETED)
                   .collect(Collectors.toList());

           // ✅ Cancel all old tasks of this type
           for (TaskManagement oldTask : tasksOfType) {
               oldTask.setStatus(TaskStatus.CANCELLED);
               taskRepository.save(oldTask);
           }

           // ✅ Create a new task for the new assignee
           TaskManagement newTask = new TaskManagement();
           newTask.setReferenceId(request.getReferenceId());
           newTask.setReferenceType(request.getReferenceType());
           newTask.setTask(taskType);
           newTask.setAssigneeId(request.getAssigneeId());
           newTask.setStatus(TaskStatus.ASSIGNED);
           newTask.setPriority(Priority.MEDIUM); // or based on business logic
           newTask.setDescription("Task reassigned to new salesperson.");
           newTask.setTaskDeadlineTime(System.currentTimeMillis() + 86400000); // 1 day from now
           taskRepository.save(newTask);
       }

       return "Tasks reassigned successfully for reference " + request.getReferenceId();
   }


   
   /*   my logic for 2 bug  & add 1 functionality also */
   @Override
   public List<TaskManagementDto> fetchTasksByDate(TaskFetchByDateRequest request) {
       List<TaskManagement> allTasks = taskRepository.findByAssigneeIdIn(request.getAssigneeIds());

       List<TaskManagement> filtered = allTasks.stream()
           .filter(task ->
               task.getStatus() != TaskStatus.CANCELLED &&  // Exclude cancelled
               (
                   // 1. Task deadline within date range
                   (task.getTaskDeadlineTime() >= request.getStartDate() &&
                    task.getTaskDeadlineTime() <= request.getEndDate())

                   ||

                   // 2. Task deadline before startDate but still active (not completed)
                   (task.getTaskDeadlineTime() < request.getStartDate() &&
                    task.getStatus() != TaskStatus.COMPLETED)
               )
           )
           .collect(Collectors.toList());

       return taskMapper.modelListToDtoList(filtered);
   }
   
   
   
   
   
   /*add 2 functionality*/
   
   
   @Override
   public TaskManagementDto updateTaskPriority(UpdatePriorityRequest request) {
       TaskManagement task = taskRepository.findById(request.getTaskId())
           .orElseThrow(() -> new RuntimeException("Task not found with ID: " + request.getTaskId()));

       task.setPriority(request.getNewPriority());
       TaskManagement updated = taskRepository.save(task);

       return taskMapper.modelToDto(updated);
   }

   /*task 3*/

   private void addActivity(TaskManagement task, String message) {
	    TaskActivityLog log = new TaskActivityLog();
	    log.setEvent(message);
	    log.setTimestamp(System.currentTimeMillis());
	    task.getActivityHistory().add(log);
	}
   /*task 3*/

	private void addComment(TaskManagement task, String commenter, String message) {
	    TaskComment comment = new TaskComment();
	    comment.setCommenter(commenter);
	    comment.setMessage(message);
	    comment.setTimestamp(System.currentTimeMillis());
	    task.getComments().add(comment);
	    addActivity(task, commenter + " added a comment.");
	}
	 /*task 3*/

	@Override
	public TaskManagementDto addComment(AddCommentRequest request) {
	    TaskManagement task = taskRepository.findById(request.getTaskId())
	        .orElseThrow(() -> new RuntimeException("Task not found"));

	    addComment(task, request.getCommenter(), request.getMessage());
	    taskRepository.save(task);

	    return taskMapper.modelToDto(task);
	}

   
   
   
}


