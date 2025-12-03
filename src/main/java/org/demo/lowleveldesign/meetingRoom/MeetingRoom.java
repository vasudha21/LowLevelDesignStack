package org.demo.lowleveldesign.meetingRoom;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

class MeetingSlot implements Comparable<MeetingSlot> {
    private final String meetingId;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    public MeetingSlot(String meetingId, LocalDateTime startTime, LocalDateTime endTime){
        if(endTime.isBefore(startTime) || endTime.equals(startTime)) throw new IllegalArgumentException("end time must be after start time");
        this.meetingId = meetingId;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getMeetingId() {
        return meetingId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    @Override
    public int compareTo(MeetingSlot o) {
        return this.startTime.compareTo(o.startTime);
    }

    @Override
    public String toString() {
        return String.format("[%s: %s -> %s]", meetingId, startTime, endTime);
    }
}

class Room{
    private final String roomId;
    private final int capacity;

    private final List<MeetingSlot> meetingSlots = new ArrayList<>();

    public Room(String roomId, int capacity){
        this.roomId = roomId;
        this.capacity = capacity;
    }

    public String getRoomId() {
        return roomId;
    }

    public int getCapacity() {
        return capacity;
    }

    public List<MeetingSlot> getMeetingSlots() {
        return meetingSlots;
    }

    public void addMeetingLinear(MeetingSlot slot){
        int pos = 0;
        while(pos < meetingSlots.size() && meetingSlots.get(pos).getStartTime().isBefore(slot.getEndTime())) pos++;
        meetingSlots.add(pos, slot);
    }

    public OptionalLong availableIntervalsInGapMinutes(LocalDateTime startTime, LocalDateTime endTime){
        LocalDateTime prevEnd = null;

        for(MeetingSlot booked: meetingSlots){
            LocalDateTime gapStart = (prevEnd == null)? null:prevEnd;
            LocalDateTime gapEnd = booked.getStartTime();

            if(fitsInGap(gapStart, gapEnd, startTime, endTime)){
                Long gapSize = computeGapSizeInMinutes(gapStart, gapEnd);
                return OptionalLong.of(gapSize);
            }
            prevEnd = booked.getEndTime();
        }

        LocalDateTime gapStart = (prevEnd==null)?null:prevEnd;
        LocalDateTime gapEnd = null;
        if(fitsInGap(gapStart, gapEnd, startTime, endTime)){
            Long gapSize = computeGapSizeInMinutes(gapStart, gapEnd);
            return OptionalLong.of(gapSize);
        }
        return OptionalLong.empty();
    }

    public boolean fitsInGap(LocalDateTime gapStart, LocalDateTime gapEnd, LocalDateTime startTime, LocalDateTime endTime){
        boolean startAfterOrAtGapStart = gapStart==null || !startTime.isBefore(gapStart);
        boolean endBeforeOrAtGapEnd = gapEnd==null || !endTime.isAfter(gapEnd);
        return startAfterOrAtGapStart && endBeforeOrAtGapEnd;
    }

    public Long computeGapSizeInMinutes(LocalDateTime gapStart, LocalDateTime gapEnd){
        final Long HUGE = Long.MAX_VALUE/4;
        if(gapStart==null || gapEnd==null) return HUGE;
        else {
            Long minutes = ChronoUnit.MINUTES.between(gapStart, gapEnd);
            return minutes<0?0:minutes;
        }
    }

    public boolean haveConflicts(LocalDateTime start, LocalDateTime end){
        for(MeetingSlot s:meetingSlots){
            if(intervalOverlap(start, end, s.getStartTime(), s.getEndTime())) return true;
        }
        return false;
    }

    public boolean intervalOverlap(LocalDateTime aStart, LocalDateTime aEnd, LocalDateTime bStart, LocalDateTime bEnd){
        return aStart.isBefore(bEnd) && bStart.isBefore(bEnd);
    }
}

class MeetingScheduler{
    private final List<Room> rooms = new ArrayList<>();

    public MeetingScheduler(Collection<Room> initialRooms){
        if(initialRooms!=null) rooms.addAll(initialRooms);
    }

    public void addRoom(Room room){
        rooms.add(room);
    }

    public boolean schedule(String meetingId, LocalDateTime startTime, LocalDateTime endTime, int requiredCapacity){
        if(endTime.isBefore(startTime) || endTime.equals(startTime)) throw new IllegalArgumentException("end time must be before start time");

        List<Room> availableByCapacity = new ArrayList<>();
        for(Room room: rooms){
            if(room.getCapacity()> requiredCapacity) availableByCapacity.add(room);
        }

        Room bestRoom = null;
        long bestGap = Long.MAX_VALUE;

        for(Room room: availableByCapacity){
            OptionalLong gapSizeOpt = room.availableIntervalsInGapMinutes(startTime, endTime);
            if(gapSizeOpt.isPresent()){
                long gapSize = gapSizeOpt.getAsLong();
                if(gapSize < bestGap) {
                    bestGap = gapSize;
                    bestRoom = room;
                }
            }
        }
        if(bestRoom == null) return false;
        MeetingSlot meetingSlot = new MeetingSlot(meetingId, startTime, endTime);
        bestRoom.addMeetingLinear(meetingSlot);
        return true;
    }

    public List<Room> getRooms() {
        return Collections.unmodifiableList(rooms);
    }

    public void printSchedules(){
        System.out.println("Meeting slots:");
        for(Room room: rooms){
            System.out.println(room + "schedule");
            for(MeetingSlot slot: room.getMeetingSlots()){
                System.out.println(" "+slot);
            }
        }
    }
}
public class MeetingRoom {
    public static void main(String[] args) {
        MeetingScheduler meetingScheduler = new MeetingScheduler(Arrays.asList());

        Room room1 = new Room("room1", 6);
        Room room2 = new Room("room2", 10);
        meetingScheduler.addRoom(room1);
        meetingScheduler.addRoom(room2);

        LocalDateTime today = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        room2.addMeetingLinear(new MeetingSlot("existing-1", today.plusHours(9), today.plusHours(12)));

        // Try to schedule meeting 9-10 requiring capacity 4 -> should prefer room1
        boolean scheduled = meetingScheduler.schedule("meet-9-10", today.plusHours(9), today.plusHours(10), 4);
        System.out.println("Scheduled meet-9-10? " + scheduled);

        // Try to schedule another meeting 10-11 requiring capacity 8 -> must go to room2 (room1 capacity 6)
        boolean scheduled2 = meetingScheduler.schedule("meet-10-11", today.plusHours(10), today.plusHours(11), 8);
        System.out.println("Scheduled meet-10-11? " + scheduled2);

        // Print schedules
        meetingScheduler.printSchedules();

    }
}
