package com.attendance.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

import com.attendance.model.Attendance;
import com.attendance.repository.AttendanceRepository;

@Service
public class AttendanceService {

    @Autowired
    private AttendanceRepository repo;

    public Attendance markAttendance(Attendance attendance){
        return repo.save(attendance);
    }

    public List<Attendance> getAllAttendance(){
        return repo.findAll();
    }
}