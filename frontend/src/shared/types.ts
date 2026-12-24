// Types of the CineRent API (records returned by the services).

export type Role = 'CLERK' | 'STORE_MANAGER' | 'COMPANY_ADMIN' | 'CUSTOMER' | 'PLATFORM_OPERATOR';
export type CopyStatus = 'AVAILABLE' | 'RESERVED' | 'RENTED' | 'DAMAGED' | 'IN_REPAIR' | 'WITHDRAWN';
export type PaymentMethod = 'CASH' | 'CARD';

export interface AppUser {
  accountId: number;
  companyId: number | null;
  companyName: string | null;
  role: Role;
  /** the role and the roles it includes (COMPANY_ADMIN > STORE_MANAGER > CLERK) */
  roles: Role[];
  employeeId: number | null;
  storeId: number | null;
  storeName: string | null;
  customerId: number | null;
  displayName: string;
}

export interface LoginResponse {
  token: string;
  refreshToken: string;
  expiresAt: string;
  user: AppUser;
}

export interface MediaCopy {
  id: number;
  barcode: string;
  status: CopyStatus;
}

export interface RentalItem {
  rentalId: number;
  copy: MediaCopy;
  movieId: number;
  title: string;
  formatCode: string;
  rentedAt: string;
  dueDate: string;
  returnedAt: string | null;
  fee: number;
  lateFee: number;
  daysLate: number | null;
  customerId: number;
  customerCardNo: string;
  customerName: string;
}

export interface CheckOutResponse {
  rental: { id: number; rentedAt: string; amountDue: number };
  items: RentalItem[];
  amountPaid: number;
}

export interface CheckInResponse {
  /** item.copy.status RESERVED: put the copy on the shelf of reservations */
  item: RentalItem;
  lateFee: number;
}

export interface CustomerView {
  customerId: number;
  cardNo: string;
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber: string | null;
  birthDate: string;
  age: number;
  blocked: boolean;
  unpaidLateFees: number;
  outstandingBalance: number;
  openItems: number;
  readyReservations: number;
}

export interface ReservationView {
  reservationId: number;
  movieId: number;
  title: string;
  storeId: number;
  storeName: string;
  formatCode: string | null;
  barcode: string | null;
  status: string;
  reservedAt: string;
  expiresAt: string | null;
}

export interface CustomerDetails {
  customer: CustomerView;
  openItems: RentalItem[];
  readyReservations: ReservationView[];
}

export interface OverdueItem {
  rentalId: number;
  storeId: number;
  customerId: number;
  cardNo: string;
  customerName: string;
  phoneNumber: string | null;
  barcode: string;
  title: string;
  formatCode: string;
  dueDate: string;
  daysOverdue: number;
  lateFeeSoFar: number;
}

export interface MovieSummary {
  movieId: number;
  title: string;
  originalTitle: string | null;
  releaseYear: number;
  runtimeMin: number;
  ageRating: string;
  newRelease: boolean;
  genres: string | null;
  directors: string | null;
  availableCopies: number;
}

export interface Availability {
  storeId: number;
  storeName: string;
  formatCode: string;
  totalCopies: number;
  availableCopies: number;
}

export interface MovieDetails {
  movie: MovieSummary;
  description: string | null;
  credits: { name: string; role: string; characterName: string | null }[];
  availability: Availability[];
}

export interface Genre {
  genreId: number;
  name: string;
  parentGenreId: number | null;
}

export interface Store {
  storeId: number;
  name: string;
  street: string;
  postalCode: string;
  city: string;
}

export interface CompanyView {
  companyId: number;
  taxId: string;
  name: string;
  deploymentModel: string;
  rentalLimit: number;
  reservationLimit: number;
  createdOn: string;
}

export interface ApiErrorBody {
  code: string;
  detail: string;
  data: Record<string, unknown>;
}

export interface InventoryStore {
  storeId: number;
  name: string;
  city: string;
}

export interface InventoryCopy {
  copyId: number;
  barcode: string;
  movieId: number;
  title: string;
  storeId: number;
  storeName: string;
  formatCode: string;
  status: string;
}

export interface PriceVersion {
  priceListId: number;
  formatCode: string;
  newRelease: boolean;
  validFrom: string;
  validTo: string | null;
  dailyRate: number;
  dailyLateFee: number;
  rentalDays: number;
}
