import { Navigate, Route, Routes } from 'react-router-dom'
import { AppShell } from './components/AppShell'
import { AddOwnerPage } from './features/owners/AddOwnerPage'
import { EditOwnerPage } from './features/owners/EditOwnerPage'
import { OwnerDetailsPage } from './features/owners/OwnerDetailsPage'
import { OwnersPage } from './features/owners/OwnersPage'
import { AddPetPage } from './features/pets/AddPetPage'
import { EditPetPage } from './features/pets/EditPetPage'

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<AppShell />}>
        <Route path="/owners" element={<OwnersPage />} />
        <Route path="/owners/new" element={<AddOwnerPage />} />
        <Route path="/owners/:ownerId" element={<OwnerDetailsPage />} />
        <Route path="/owners/:ownerId/edit" element={<EditOwnerPage />} />
        <Route path="/owners/:ownerId/pets/new" element={<AddPetPage />} />
        <Route path="/owners/:ownerId/pets/:petId/edit" element={<EditPetPage />} />
        <Route path="*" element={<Navigate to="/owners" replace />} />
      </Route>
    </Routes>
  )
}
