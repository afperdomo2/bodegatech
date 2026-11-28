import { CommonModule } from '@angular/common';
import type { OnInit } from '@angular/core';
import { ChangeDetectionStrategy, Component, computed, effect, inject, signal, type TemplateRef, ViewChild } from '@angular/core';
import type { CategoryDto, CreateCategoryRequest, UpdateCategoryRequest } from '../../../../../core/models/category.models';
import { DataTable, type DataTableColumn } from '../../../../../shared/components/data-table/data-table';
import { BtCellDirective } from '../../../../../shared/components/data-table/data-table-cell.directive';
import { PageHeader } from '../../../../../shared/components/page-header/page-header';
import { Button } from '../../../../../shared/components/button/button';
import { ToggleSwitchComponent } from '../../../../../core/components/toggle-switch.component';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { CategoryStateService } from '../../state/category-state.service';

@Component({
  selector: 'bt-categories',
  standalone: true,
  imports: [
    CommonModule,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    ToggleSwitchComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './categories.html',
  styleUrl: './categories.scss',
})
export class CategoriesComponent implements OnInit {
  protected state = inject(CategoryStateService);
  protected modalService = inject(ModalService);
  protected toastService = inject(ToastService);

  @ViewChild('createModalTemplate') createModalTemplate!: TemplateRef<Record<string, never>>;
  @ViewChild('editModalTemplate') editModalTemplate!: TemplateRef<Record<string, never>>;
  @ViewChild('deleteModalTemplate') deleteModalTemplate!: TemplateRef<Record<string, never>>;

  formName = signal('');
  formDescription = signal('');
  editingIsActive = signal(true);
  nameTouched = signal(false);
  descriptionTouched = signal(false);
  selectedCategory = signal<CategoryDto | null>(null);
  pendingAction = signal<'create' | 'edit' | 'delete' | null>(null);
  isActiveFilter = signal<'all' | 'active' | 'inactive'>('all'); // 'all' (null), 'active' (true), 'inactive' (false)

  nameError = computed((): string | null => {
    if (!this.nameTouched()) return null;
    const val = this.formName().trim();
    if (!val) return 'El nombre es obligatorio';
    if (val.length < 2) return 'Mínimo 2 caracteres';
    if (val.length > 100) return 'Máximo 100 caracteres';
    return null;
  });

  descriptionError = computed((): string | null => {
    if (!this.descriptionTouched()) return null;
    const val = this.formDescription().trim();
    if (val.length > 500) return 'Máximo 500 caracteres';
    return null;
  });

  hasClientErrors = computed(() => {
    const name = this.formName().trim();
    if (!name || name.length < 2 || name.length > 100) return true;
    if (this.formDescription().trim().length > 500) return true;
    return false;
  });

  isFormValid = computed(() => this.formName().trim().length > 0);

  tableColumns: DataTableColumn[] = [
    { key: 'name', label: 'Nombre', type: 'text', align: 'left' },
    { key: 'description', label: 'Descripción', type: 'truncate', align: 'left', width: '26rem' },
    { key: 'isActive', label: 'Estado', type: 'badge', align: 'center' },
    { key: 'createdAt', label: 'Creado', type: 'date' },
    { key: 'actions', label: 'Acciones', align: 'center' },
  ];

  constructor() {
    effect(() => {
      if (this.state.operationSuccess() > 0) {
        this.modalService.close();

        const messages = {
          create: 'Categoría creada correctamente',
          edit: 'Categoría actualizada correctamente',
          delete: 'Categoría eliminada correctamente',
        };

        const action = this.pendingAction();
        if (action) {
          this.toastService.success(messages[action]);
          this.pendingAction.set(null);
        }
      }
    });

    effect(() => {
      if (!this.modalService.isOpen()) {
        this.state.clearErrors();
        this.formName.set('');
        this.formDescription.set('');
        this.editingIsActive.set(true);
        this.selectedCategory.set(null);
        this.nameTouched.set(false);
        this.descriptionTouched.set(false);
      }
    });

    effect(() => {
      if (this.state.selectedDetail()) {
        const detail = this.state.selectedDetail();
        if (detail) {
          this.formName.set(detail.name);
          this.formDescription.set(detail.description || '');
          this.editingIsActive.set(detail.isActive);
        }
      }
    });

    effect(() => {
      if (this.state.generalError()) {
        this.toastService.error(this.state.generalError() || 'Error desconocido');
      }
    });
  }

  ngOnInit(): void {
    this.state.loadCategories(0, this.state.pageSize());
  }

  private markAllTouched(): void {
    this.nameTouched.set(true);
    this.descriptionTouched.set(true);
  }

  openCreateModal(): void {
    this.formName.set('');
    this.formDescription.set('');
    this.modalService.open({
      title: 'Nueva Categoría',
      template: this.createModalTemplate,
      size: 'md',
      onConfirm: () => this.confirmCreateCategory(),
      isLoading: () => this.state.isSaving(),
      onCancel: () => {},
    });
  }

   confirmCreateCategory(): false | void {
    this.markAllTouched();

    if (this.hasClientErrors()) {
      return false;
    }

    this.pendingAction.set('create');
    const request: CreateCategoryRequest = {
      name: this.formName(),
      description: this.formDescription() || undefined,
    };

    this.state.createCategory(request);
  }

  openEditModal(category: CategoryDto): void {
    this.selectedCategory.set(category);
    this.state.loadCategoryById(category.id);
    this.modalService.open({
      title: 'Editar Categoría',
      template: this.editModalTemplate,
      size: 'md',
      onConfirm: () => this.confirmEditCategory(),
      isLoading: () => this.state.isSaving() || this.state.isLoadingDetail(),
      onCancel: () => {},
    });
  }

   confirmEditCategory(): false | void {
    this.markAllTouched();

    if (this.hasClientErrors() || !this.selectedCategory()) {
      return false;
    }

    this.pendingAction.set('edit');
    const request: UpdateCategoryRequest = {
      name: this.formName(),
      description: this.formDescription() || undefined,
      isActive: this.editingIsActive(),
    };

    this.state.updateCategory(this.selectedCategory()!.id, request);
  }

  openDeleteModal(category: CategoryDto): void {
    this.selectedCategory.set(category);
    this.modalService.open({
      title: 'Eliminar Categoría',
      template: this.deleteModalTemplate,
      size: 'md',
      onConfirm: () => this.confirmDeleteCategory(),
      isLoading: () => this.state.isDeleting(),
      onCancel: () => {},
    });
  }

   confirmDeleteCategory(): void {
     if (!this.selectedCategory()) return;
     this.pendingAction.set('delete');
     this.state.deleteCategory(this.selectedCategory()!.id);
   }

   onIsActiveFilterChange(value: string): void {
     let isActive: boolean | null = null;
     if (value === 'active') {
       isActive = true;
     } else if (value === 'inactive') {
       isActive = false;
     }
     // Volver a la primera página con el nuevo filtro
     this.state.loadCategories(0, this.state.pageSize(), isActive);
   }

   onPageChange(newPage: number): void {
     const filterValue = this.state.isActiveFilter();
     this.state.loadCategories(newPage - 1, this.state.pageSize(), filterValue);
   }

  onEditClick(category: unknown): void {
    this.openEditModal(category as CategoryDto);
  }

  onDeleteClick(category: unknown): void {
    this.openDeleteModal(category as CategoryDto);
  }

  refreshCategories(): void {
    this.state.loadCategories(this.state.currentPage(), this.state.pageSize());
  }

  getCurrentPageForDataTable(): number {
    return this.state.currentPage() + 1;
  }
}
