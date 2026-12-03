import { Test, TestingModule } from '@nestjs/testing';
import { Request } from 'express';
import { ClassesController } from './classes.controller';
import { ClassesService } from '../services/classes.service';
import { UsersService } from '../services/users.service';
import { CreateClassDto } from '../dto/classes.dto';
import { BadRequestException } from '@nestjs/common';

const mockClassesService = {
  create: jest.fn(),
  findAllByCourse: jest.fn(),
  findOne: jest.fn(),
  findOneForUser: jest.fn(),
  attendanceList: jest.fn(),
  update: jest.fn(),
  remove: jest.fn(),
  registerAttendance: jest.fn(),
  registerWithToken: jest.fn(),
  removeAttendance: jest.fn(),
  markPresentByTeacher: jest.fn(),
};

const mockUsersService = {};

describe('ClassesController', () => {
  let controller: ClassesController;
  let service: typeof mockClassesService;

  beforeEach(async () => {
    const module: TestingModule = await Test.createTestingModule({
      controllers: [ClassesController],
      providers: [
        { provide: ClassesService, useValue: mockClassesService },
        { provide: UsersService, useValue: mockUsersService },
      ],
    }).compile();

    controller = module.get<ClassesController>(ClassesController);
    service = module.get(ClassesService);
  });

  afterEach(() => {
    jest.clearAllMocks();
  });

  const teacherReq = {
    user: { id: 't1', role: 'TEACHER' },
  } as unknown as Request;

  it('should create class', async () => {
    const dto = { topic: 'T', date: '2023-01-01', courseId: 'c1' };
    await controller.create(dto as CreateClassDto, teacherReq);
    expect(service.create).toHaveBeenCalledWith(dto, teacherReq.user);
  });

  it('should find one class', async () => {
    const req = { user: { id: 't1', role: 'TEACHER' } };
    await controller.findOne('cl1', req as unknown as Request);
    expect(service.findOneForUser).toHaveBeenCalledWith('cl1', req.user);
  });

  it('should list class attendance', async () => {
    const req = { user: { id: 's1', role: 'STUDENT' } };
    await controller.attendanceList('cl1', req as unknown as Request);
    expect(service.attendanceList).toHaveBeenCalledWith('cl1', req.user);
  });

  it('should update class', async () => {
    const dto = { topic: 'New' };
    await controller.update('cl1', dto, teacherReq);
    expect(service.update).toHaveBeenCalledWith('cl1', dto, teacherReq.user);
  });

  it('should remove class', async () => {
    await controller.remove('cl1', teacherReq);
    expect(service.remove).toHaveBeenCalledWith('cl1', teacherReq.user);
  });

  describe('registerAttendance', () => {
    it('should register a student with their own ID and BLE token', async () => {
      const result = { id: 'a1', classId: 'c1', studentId: 's1' };
      const req = { user: { id: 's1', role: 'STUDENT' } };
      service.registerWithToken.mockResolvedValue(result);

      await expect(
        controller.registerAttendance(
          'c1',
          { token: '0a1b2c3d4e5f' },
          req as unknown as Request,
        ),
      ).resolves.toEqual(result);
      expect(service.registerWithToken).toHaveBeenCalledWith(
        'c1',
        's1',
        '0a1b2c3d4e5f',
      );
    });

    it('should register attendance for teacher using provided studentID', async () => {
      const result = { id: 'a1', classId: 'c1', studentId: 's2' };
      const req = { user: { id: 't1', role: 'TEACHER' } };
      service.markPresentByTeacher.mockResolvedValue(result);

      await expect(
        controller.registerAttendance(
          'c1',
          { studentId: 's2' },
          req as unknown as Request,
        ),
      ).resolves.toEqual(result);
      expect(service.markPresentByTeacher).toHaveBeenCalledWith(
        'c1',
        's2',
        req.user,
      );
    });

    it('should throw BadRequestException if teacher provides no studentId', () => {
      const req = { user: { id: 't1', role: 'TEACHER' } };
      expect(() =>
        controller.registerAttendance('c1', {}, req as unknown as Request),
      ).toThrow(BadRequestException);
    });
  });

  it('should remove attendance', async () => {
    await controller.removeAttendance('cl1', 's1', false, teacherReq);
    expect(service.removeAttendance).toHaveBeenCalledWith(
      'cl1',
      's1',
      false,
      teacherReq.user,
    );
  });

  it('should remove attendance and block the student', async () => {
    await controller.removeAttendance('cl1', 's1', true, teacherReq);
    expect(service.removeAttendance).toHaveBeenCalledWith(
      'cl1',
      's1',
      true,
      teacherReq.user,
    );
  });
});
