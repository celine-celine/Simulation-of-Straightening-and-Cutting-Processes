import java.util.PriorityQueue;
import java.util.Comparator;

// 工件类：承载状态信息，体现逻辑依赖
class Workpiece {
    private final int id;
    private boolean isStraightened;
    private boolean straighteningPassed;

    public Workpiece(int id) {
        this.id = id;
        this.isStraightened = false;
        this.straighteningPassed = false;
    }

    // Getters and Setters
    public int getId() { return id; }
    public boolean isStraightened() { return isStraightened; }
    public void setStraightened(boolean straightened) { isStraightened = straightened; }
    public boolean isStraighteningPassed() { return straighteningPassed; }
    public void setStraighteningPassed(boolean straighteningPassed) { this.straighteningPassed = straighteningPassed; }
}

// 校形机类
class StraighteningPress {
    private final int id;
    private String status; // "IDLE", "BUSY"
    private Workpiece currentJob;

    public StraighteningPress(int id) {
        this.id = id;
        this.status = "IDLE";
    }

    // Getters and Setters
    public int getId() { return id; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Workpiece getCurrentJob() { return currentJob; }
    public void setCurrentJob(Workpiece currentJob) { this.currentJob = currentJob; }
}

// 数控切割机类
class CNCMachine {
    private final int id;
    private String status; // "IDLE", "BUSY"
    private Workpiece currentJob;

    public CNCMachine(int id) {
        this.id = id;
        this.status = "IDLE";
    }

    // Getters and Setters
    public int getId() { return id; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Workpiece getCurrentJob() { return currentJob; }
    public void setCurrentJob(Workpiece currentJob) { this.currentJob = currentJob; }
}

// 天车类：核心共享资源，体现资源竞争
class Crane {
    private final int id;
    private String status; // "AVAILABLE", "BUSY"

    public Crane(int id) {
        this.id = id;
        this.status = "AVAILABLE";
    }

    // Getters and Setters
    public int getId() { return id; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    // 尝试分配天车
    public synchronized boolean allocate() {
        if ("AVAILABLE".equals(this.status)) {
            this.status = "BUSY";
            return true;
        }
        return false;
    }

    // 释放天车
    public synchronized void release() {
        this.status = "AVAILABLE";
    }
}

// 事件基类
abstract class Event {
    protected double scheduledTime;

    public Event(double scheduledTime) {
        this.scheduledTime = scheduledTime;
    }

    public double getScheduledTime() {
        return scheduledTime;
    }

    public abstract void execute();

    public void setScheduledTime(double time) {
        this.scheduledTime = time;
    }
}

// 简化的仿真引擎
class Simulator {
    private double currentTime;
    private PriorityQueue<Event> eventQueue;
    private Crane crane;

    public Simulator() {
        this.currentTime = 0.0;
        this.eventQueue = new PriorityQueue<>(Comparator.comparingDouble(Event::getScheduledTime));
        this.crane = new Crane(1); // 创建天车实例
    }

    public double getCurrentTime() {
        return currentTime;
    }

    public Crane getCrane() {
        return crane;
    }

    public void scheduleEvent(Event event) {
        eventQueue.add(event);
    }

    public void run() {
        while (!eventQueue.isEmpty() && currentTime < 1000) { // 设置一个最大仿真时间
            Event nextEvent = eventQueue.poll();
            currentTime = nextEvent.getScheduledTime();
            nextEvent.execute();
        }
    }
}

// 开始校形事件
class StraightenStartEvent extends Event {
    private StraighteningPress press;
    private Workpiece workpiece;
    private Simulator sim;

    public StraightenStartEvent(double scheduledTime, StraighteningPress press, Workpiece workpiece, Simulator sim) {
        super(scheduledTime);
        this.press = press;
        this.workpiece = workpiece;
        this.sim = sim;
    }

    @Override
    public void execute() {
        Crane crane = sim.getCrane();
        
        // 1. 竞争获取天车资源
        if (crane.allocate()) {
            System.out.printf("%.2f: Crane %d allocated to Straightening Press %d for Workpiece %d.%n", 
                             sim.getCurrentTime(), crane.getId(), press.getId(), workpiece.getId());
        } else {
            // 天车被占用，延迟重试
            System.out.printf("%.2f: Crane busy. StraightenStartEvent for WP%d delayed.%n", 
                             sim.getCurrentTime(), workpiece.getId());
            sim.scheduleEvent(new StraightenStartEvent(sim.getCurrentTime() + 5.0, press, workpiece, sim));
            return;
        }

        // 2. 资源获取成功，开始校形
        press.setStatus("BUSY");
        press.setCurrentJob(workpiece);
        double processingTime = 30.0 + (Math.random() * 10 - 5); // 25-35秒加工时间
        System.out.printf("%.2f: Straightening of WP%d started. Estimated time: %.1f%n", 
                         sim.getCurrentTime(), workpiece.getId(), processingTime);
        
        // 3. 调度完成事件
        sim.scheduleEvent(new StraightenFinishEvent(sim.getCurrentTime() + processingTime, press, workpiece, sim));
    }
}

// 校形完成事件
class StraightenFinishEvent extends Event {
    private StraighteningPress press;
    private Workpiece workpiece;
    private Simulator sim;

    public StraightenFinishEvent(double scheduledTime, StraighteningPress press, Workpiece workpiece, Simulator sim) {
        super(scheduledTime);
        this.press = press;
        this.workpiece = workpiece;
        this.sim = sim;
    }

    @Override
    public void execute() {
        // 1. 加工完成
        press.setStatus("IDLE");
        boolean success = Math.random() > 0.1; // 90%合格率
        workpiece.setStraightened(true);
        workpiece.setStraighteningPassed(success);

        // 2. 释放天车资源
        Crane crane = sim.getCrane();
        crane.release();
        System.out.printf("%.2f: Straightening of WP%d finished. Result: %s. Crane released.%n", 
                         sim.getCurrentTime(), workpiece.getId(), success ? "SUCCESS" : "FAIL");

        // 3. 逻辑依赖判断：根据结果调度下一事件
        if (success) {
            // 合格，流向数控切割
            CNCMachine cncMachine = new CNCMachine(1); // 假设只有一台切割机
            sim.scheduleEvent(new CutStartEvent(sim.getCurrentTime(), cncMachine, workpiece, sim));
        } else {
            // 不合格，流转到报废或返工区域
            System.out.printf("%.2f: WP%d sent to rework/scrap.%n", sim.getCurrentTime(), workpiece.getId());
        }
    }
}

// 开始切割事件
class CutStartEvent extends Event {
    private CNCMachine cncMachine;
    private Workpiece workpiece;
    private Simulator sim;

    public CutStartEvent(double scheduledTime, CNCMachine cncMachine, Workpiece workpiece, Simulator sim) {
        super(scheduledTime);
        this.cncMachine = cncMachine;
        this.workpiece = workpiece;
        this.sim = sim;
    }

    @Override
    public void execute() {
        // 1. 逻辑依赖检查
        if (!(workpiece.isStraightened() && workpiece.isStraighteningPassed())) {
            System.out.printf("%.2f: ERROR: WP%d cannot be cut. Straightening failed or not done.%n", 
                             sim.getCurrentTime(), workpiece.getId());
            return; // 终止事件
        }

        Crane crane = sim.getCrane();
        
        // 2. 竞争获取天车资源
        if (crane.allocate()) {
            System.out.printf("%.2f: Crane %d allocated to CNC Machine %d for WP%d.%n", 
                             sim.getCurrentTime(), crane.getId(), cncMachine.getId(), workpiece.getId());
        } else {
            // 天车被占用，延迟重试
            System.out.printf("%.2f: Crane busy. CutStartEvent for WP%d delayed.%n", 
                             sim.getCurrentTime(), workpiece.getId());
            sim.scheduleEvent(new CutStartEvent(sim.getCurrentTime() + 5.0, cncMachine, workpiece, sim));
            return;
        }

        // 3. 资源获取成功，开始切割
        cncMachine.setStatus("BUSY");
        cncMachine.setCurrentJob(workpiece);
        double processingTime = 25.0 + (Math.random() * 8 - 4); // 21-29秒加工时间
        System.out.printf("%.2f: Cutting of WP%d started. Estimated time: %.1f%n", 
                         sim.getCurrentTime(), workpiece.getId(), processingTime);
        
        // 4. 调度完成事件
        sim.scheduleEvent(new CutFinishEvent(sim.getCurrentTime() + processingTime, cncMachine, workpiece, sim));
    }
}

// 切割完成事件
class CutFinishEvent extends Event {
    private CNCMachine cncMachine;
    private Workpiece workpiece;
    private Simulator sim;

    public CutFinishEvent(double scheduledTime, CNCMachine cncMachine, Workpiece workpiece, Simulator sim) {
        super(scheduledTime);
        this.cncMachine = cncMachine;
        this.workpiece = workpiece;
        this.sim = sim;
    }

    @Override
    public void execute() {
        // 1. 加工完成
        cncMachine.setStatus("IDLE");
        cncMachine.setCurrentJob(null);

        // 2. 释放天车资源
        Crane crane = sim.getCrane();
        crane.release();
        System.out.printf("%.2f: Cutting of WP%d finished. Crane released.%n", 
                         sim.getCurrentTime(), workpiece.getId());

        // 3. 工件流转至下一工序或完成
        System.out.printf("%.2f: WP%d completed.%n", sim.getCurrentTime(), workpiece.getId());
    }
}

public class Main {
    public static void main(String[] args) {
        // 初始化仿真器
        Simulator sim = new Simulator();
        
        // 创建初始工件和设备
        Workpiece wp1 = new Workpiece(1);
        StraighteningPress press = new StraighteningPress(1);
        
        // 调度第一个校形开始事件
        sim.scheduleEvent(new StraightenStartEvent(0.0, press, wp1, sim));
        
        // 运行仿真
        sim.run();
        
        System.out.println("Simulation completed.");
    }
}