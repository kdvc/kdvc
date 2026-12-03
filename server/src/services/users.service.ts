import {
  Injectable,
  NotFoundException,
  ConflictException,
  ForbiddenException,
} from '@nestjs/common';
import * as bcrypt from 'bcrypt';
import { Prisma, Role } from '../../prisma/generated/prisma/client';
import { PrismaService } from '../database/prisma.service';
import { CreateUserDto, UpdateUserDto } from '../dto/users.dto';

const DEVICE_TAKEN_MESSAGE =
  'Esta conta já está vinculada a outro celular. Peça a um professor seu para liberar a troca.';

@Injectable()
export class UsersService {
  constructor(private readonly prisma: PrismaService) {}

  async create(data: CreateUserDto) {
    const existing = await this.prisma.user.findUnique({
      where: { email: data.email },
    });
    if (existing) {
      throw new ConflictException(
        `User with email ${data.email} already exists`,
      );
    }

    const hashedPassword = await bcrypt.hash(data.password, 10);
    return this.prisma.user.create({
      data: { ...data, password: hashedPassword },
    });
  }

  async findAll() {
    return this.prisma.user.findMany();
  }

  async findOne(id: string) {
    const user = await this.prisma.user.findUnique({
      where: { id },
    });

    if (!user) {
      throw new NotFoundException(`User with ID ${id} not found`);
    }

    return user;
  }

  async findStudent(id: string) {
    const user = await this.findOne(id);

    if (user.role !== Role.STUDENT) {
      throw new NotFoundException(`User with ID ${id} is not a student`);
    }

    return user;
  }

  async findTeacher(id: string) {
    const user = await this.findOne(id);

    if (user.role !== Role.TEACHER) {
      throw new NotFoundException(`User with ID ${id} is not a teacher`);
    }

    return user;
  }

  async update(id: string, data: UpdateUserDto) {
    await this.findOne(id);

    const cleaned = Object.fromEntries(
      Object.entries(data).filter(([, value]) => value != null),
    ) as UpdateUserDto;

    return this.prisma.user.update({
      where: { id },
      data: cleaned,
    });
  }

  async remove(id: string) {
    await this.findOne(id); // Check if exists

    return this.prisma.user.delete({
      where: { id },
    });
  }

  // Includes the password hash and device: only auth code calls these.
  async findByEmail(email: string) {
    return this.prisma.user.findUnique({
      where: { email },
      omit: { password: false, deviceId: false },
    });
  }

  async findByIdForAuth(id: string) {
    return this.prisma.user.findUnique({
      where: { id },
      omit: { password: false, deviceId: false },
    });
  }

  /**
   * Binds a student's account to [deviceId] on first sign-in; afterwards only
   * that phone may sign in, until a teacher of theirs releases it.
   */
  async bindDevice(
    user: { id: string; role: Role; deviceId?: string | null },
    deviceId?: string,
  ) {
    if (user.role !== Role.STUDENT) return;
    if (!deviceId) {
      throw new ForbiddenException(
        'Atualize o app para entrar: esta versão não identifica o celular.',
      );
    }
    if (user.deviceId === deviceId) return;
    if (user.deviceId) {
      throw new ConflictException(DEVICE_TAKEN_MESSAGE);
    }
    try {
      // where deviceId: null so two phones racing to bind can't both win
      const { count } = await this.prisma.user.updateMany({
        where: { id: user.id, deviceId: null },
        data: { deviceId },
      });
      if (count === 0) throw new ConflictException(DEVICE_TAKEN_MESSAGE);
    } catch (e) {
      if (
        e instanceof Prisma.PrismaClientKnownRequestError &&
        e.code === 'P2002'
      ) {
        throw new ConflictException(
          'Este celular já está vinculado à conta de outro aluno.',
        );
      }
      throw e;
    }
  }

  async releaseDevice(id: string) {
    await this.prisma.user.update({ where: { id }, data: { deviceId: null } });
  }

  async createFromGoogle(data: { email: string; name?: string }) {
    const role = this.validateEmailAndGetRole(data.email);
    const name = data.name || this.inferNameFromEmail(data.email);

    return this.prisma.user.create({
      data: {
        email: data.email,
        name,
        password: '',
        role,
      },
    });
  }

  validateEmailAndGetRole(email: string): Role {
    // Explicit teacher allowlist (comma-separated), e.g. for test accounts outside UFCG
    const teacherEmails = (process.env.TEACHER_EMAILS ?? '')
      .split(',')
      .map((e) => e.trim().toLowerCase())
      .filter(Boolean);
    if (teacherEmails.includes(email.toLowerCase())) {
      return Role.TEACHER;
    }

    if (!email.endsWith('ufcg.edu.br')) {
      throw new ForbiddenException('Only @ufcg.edu.br emails are allowed');
    }

    const [localPart, domain] = email.split('@');

    // Hack for testing/teachers: +1 in local part
    // OR specific teacher domains
    if (
      localPart.includes('+1') ||
      domain.includes('computacao') ||
      domain.includes('dsc')
    ) {
      return Role.TEACHER;
    }

    if (domain.includes('ccc')) {
      return Role.STUDENT;
    }

    // If it ends with ufcg.edu.br but doesn't match above roles, it's invalid for this system
    // Per user: "não pode adicionar um email q não seja ccc como estudante"
    throw new ForbiddenException(
      'Email must be from @ccc (Student) or @computacao/@dsc (Teacher)',
    );
  }

  inferNameFromEmail(email: string): string {
    const localPart = email.split('@')[0];
    // Remove +1 alias if present for name generation
    const cleanLocal = localPart.replace('+1', '');

    return cleanLocal
      .split('.')
      .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
      .join(' ');
  }
}
