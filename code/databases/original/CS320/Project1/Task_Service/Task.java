package task;

public class Task {
	private final String taskID;
	private String name;
	private String description;
	
	public Task(String taskID, String name, String description) {
		//Checks validity
		if ((taskID == null) || taskID.length() > 10) {
			throw new IllegalArgumentException("Invalid task ID");
		}
		if ((taskID == null) || name.length() > 20) {
			throw new IllegalArgumentException("Invalid name");
		}
		if ((taskID == null) || description.length() > 50) {
			throw new IllegalArgumentException("Invalid description");
		}
		this.taskID = taskID;
		this.name = name;
		this.description = description;
	}
	//Getters
	public String getID() { return taskID;}
	
	public String getName() { return name;}
	
	public String getDescription() { return description;}
	
	//Setters
	public void setName(String name) {
		if ((taskID == null) || name.length() > 20) {
			throw new IllegalArgumentException("Invalid name");
		}
		this.name = name;
	}
	public void setDescription(String description) {
		if ((taskID == null) || description.length() > 50) {
			throw new IllegalArgumentException("Invalid description");
		}
		this.description = description;
	}


}


