package com.attendance.controller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import com.attendance.model.Attendance;
import com.attendance.service.AttendanceService;

@RestController
@RequestMapping("/api/attendance")
@CrossOrigin("*")
public class AttendanceController {
    @Autowired
    private AttendanceService service;

    @PostMapping("/mark")
    public Attendance markAttendance(@RequestBody Attendance attendance){
        return service.markAttendance(attendance);
    }

    @GetMapping("/all")
    public List<Attendance> getAll(){
        return service.getAllAttendance();
    }
}
